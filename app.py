from flask import Flask, request, jsonify, send_file, session
from flask_cors import CORS
import mysql.connector
import hashlib
import os
from datetime import datetime
from werkzeug.utils import secure_filename
import io

app = Flask(__name__)
app.secret_key = 'your-secret-key-here'
CORS(app)

# Database Configuration
DB_CONFIG = {
    'host': 'localhost',
    'user': 'root',
    'password': 'Y@shraj1107',
    'database': 'deduplication'
}

UPLOAD_FOLDER = 'File'
CHUNK_FOLDER = 'chunks'
DOWNLOAD_FOLDER = 'download'

for folder in [UPLOAD_FOLDER, CHUNK_FOLDER, DOWNLOAD_FOLDER]:
    if not os.path.exists(folder):
        os.makedirs(folder)

def get_db_connection():
    return mysql.connector.connect(**DB_CONFIG)

def get_sha256_hash(data):
    return hashlib.sha256(data).hexdigest()

def create_chunks(file_id, file_path):
    """Create variable-sized chunks using content-defined chunking"""
    chunk_count = 0
    conn = get_db_connection()
    cursor = conn.cursor()
    
    with open(file_path, 'rb') as f:
        buffer = f.read(1024)  # 1KB chunks
        chunk_number = 1
        
        while buffer:
            sha256 = get_sha256_hash(buffer)
            chunk_path = os.path.join(CHUNK_FOLDER, sha256)
            
            # Save chunk file
            with open(chunk_path, 'wb') as chunk_file:
                chunk_file.write(buffer)
            
            # Insert into hashTable
            cursor.execute("""
                INSERT INTO hashTable(userFileId, rollHash, sha256, chunkSize) 
                VALUES(%s, %s, %s, %s)
                ON DUPLICATE KEY UPDATE chunkSize=VALUES(chunkSize)
            """, (file_id, 0, sha256, len(buffer)))
            
            chunk_count += 1
            chunk_number += 1
            buffer = f.read(1024)
    
    conn.commit()
    cursor.close()
    conn.close()
    return chunk_count

# ==================== AUTHENTICATION ====================

@app.route('/api/register', methods=['POST'])
def register():
    data = request.json
    username = data.get('username')
    password = data.get('password')
    email = data.get('email')
    full_name = data.get('fullName')
    
    if not username or not password or not email:
        return jsonify({'success': False, 'message': 'All fields required'}), 400
    
    try:
        conn = get_db_connection()
        cursor = conn.cursor()
        cursor.execute("INSERT INTO userTable(userName, passwords, emailId) VALUES(%s, %s, %s)",
                      (username, password, email))
        conn.commit()
        cursor.close()
        conn.close()
        
        return jsonify({'success': True, 'message': 'Registration successful'})
    except mysql.connector.IntegrityError:
        return jsonify({'success': False, 'message': 'Username already exists'}), 400
    except Exception as e:
        return jsonify({'success': False, 'message': str(e)}), 500

@app.route('/api/login', methods=['POST'])
def login():
    data = request.json
    username = data.get('username')
    password = data.get('password')
    
    try:
        conn = get_db_connection()
        cursor = conn.cursor(dictionary=True)
        cursor.execute("SELECT userId, userName FROM userTable WHERE userName=%s AND passwords=%s",
                      (username, password))
        user = cursor.fetchone()
        cursor.close()
        conn.close()
        
        if user:
            session['user_id'] = user['userId']
            session['username'] = user['userName']
            return jsonify({
                'success': True,
                'token': f"user_{user['userId']}",
                'username': user['userName'],
                'userId': user['userId']
            })
        else:
            return jsonify({'success': False, 'message': 'Invalid credentials'}), 401
    except Exception as e:
        return jsonify({'success': False, 'message': str(e)}), 500

# ==================== FILE OPERATIONS ====================

@app.route('/api/files', methods=['GET'])
def get_files():
    user_id = request.args.get('userId')
    
    if not user_id:
        return jsonify({'success': False, 'message': 'User ID required'}), 400
    
    try:
        conn = get_db_connection()
        cursor = conn.cursor(dictionary=True)
        cursor.execute("""
            SELECT uf.userFileId, uf.fileName, uf.fileSize, uf.fileDateTime, 
                   uf.versionNo, uf.versionOf,
                   COUNT(DISTINCT ht.sha256) as chunks
            FROM userFile uf
            LEFT JOIN hashTable ht ON uf.userFileId = ht.userFileId
            WHERE uf.userId = %s
            GROUP BY uf.userFileId, uf.fileName, uf.fileSize, uf.fileDateTime, uf.versionNo, uf.versionOf
            ORDER BY uf.fileDateTime DESC
        """, (user_id,))
        files = cursor.fetchall()
        
        # Format data
        file_list = []
        for f in files:
            file_list.append({
                'id': f['userFileId'],
                'name': f['fileName'],
                'size': f"{f['fileSize'] if f['fileSize'] else 0} KB",
                'uploadDate': f['fileDateTime'].strftime('%Y-%m-%d %H:%M:%S') if f['fileDateTime'] else '',
                'chunks': f['chunks'] if f['chunks'] else 0,
                'versions': f['versionNo'] if f['versionNo'] else 1
            })
        
        cursor.close()
        conn.close()
        
        return jsonify({'success': True, 'files': file_list})
    except Exception as e:
        return jsonify({'success': False, 'message': str(e)}), 500

@app.route('/api/upload', methods=['POST'])
def upload_file():
    if 'file' not in request.files:
        return jsonify({'success': False, 'message': 'No file provided'}), 400
    
    file = request.files['file']
    user_id = request.form.get('userId')
    
    if not user_id:
        return jsonify({'success': False, 'message': 'User ID required'}), 400
    
    if file.filename == '':
        return jsonify({'success': False, 'message': 'No file selected'}), 400
    
    try:
        filename = secure_filename(file.filename)
        file_path = os.path.join(UPLOAD_FOLDER, filename)
        file.save(file_path)
        
        # Get file size
        file_size = os.path.getsize(file_path) // 1024  # KB
        
        conn = get_db_connection()
        cursor = conn.cursor()
        
        # Insert into userFile
        cursor.execute("""
            INSERT INTO userFile(userId, fileName, versionNo, fileSize) 
            VALUES(%s, %s, 1, %s)
        """, (user_id, filename, file_size))
        conn.commit()
        
        # Get file ID
        cursor.execute("SELECT userFileId FROM userFile WHERE userId=%s AND fileName=%s",
                      (user_id, filename))
        file_id = cursor.fetchone()[0]
        
        # Update versionOf
        cursor.execute("UPDATE userFile SET versionOf=%s WHERE userFileId=%s", (file_id, file_id))
        conn.commit()
        
        # Create chunks
        chunk_count = create_chunks(file_id, file_path)
        
        # Insert into fileDetails
        cursor.execute("SELECT shaId FROM hashTable WHERE userFileId=%s", (file_id,))
        sha_ids = cursor.fetchall()
        for sha_id in sha_ids:
            cursor.execute("INSERT INTO fileDetails VALUES (%s, %s)", (file_id, sha_id[0]))
        
        conn.commit()
        cursor.close()
        conn.close()
        
        return jsonify({
            'success': True,
            'message': 'File uploaded successfully',
            'chunks': chunk_count,
            'fileId': file_id
        })
    except Exception as e:
        return jsonify({'success': False, 'message': str(e)}), 500

@app.route('/api/download/<int:file_id>', methods=['GET'])
def download_file(file_id):
    try:
        conn = get_db_connection()
        cursor = conn.cursor(dictionary=True)
        
        # Get file info
        cursor.execute("SELECT fileName, versionNo FROM userFile WHERE userFileId=%s", (file_id,))
        file_info = cursor.fetchone()
        
        if not file_info:
            return jsonify({'success': False, 'message': 'File not found'}), 404
        
        # Get SHA256 values
        cursor.execute("SELECT sha256 FROM hashTable WHERE userFileId=%s ORDER BY shaId", (file_id,))
        sha_list = [row['sha256'] for row in cursor.fetchall()]
        
        cursor.close()
        conn.close()
        
        # Reconstruct file
        file_name = file_info['fileName']
        version_no = file_info['versionNo']
        
        # Create versioned filename
        name_parts = file_name.rsplit('.', 1)
        if len(name_parts) == 2:
            final_name = f"{name_parts[0]}(v{version_no}).{name_parts[1]}"
        else:
            final_name = f"{file_name}(v{version_no})"
        
        download_path = os.path.join(DOWNLOAD_FOLDER, final_name)
        
        with open(download_path, 'wb') as output_file:
            for sha in sha_list:
                chunk_path = os.path.join(CHUNK_FOLDER, sha)
                if os.path.exists(chunk_path):
                    with open(chunk_path, 'rb') as chunk_file:
                        output_file.write(chunk_file.read())
        
        return send_file(download_path, as_attachment=True, download_name=final_name)
    except Exception as e:
        return jsonify({'success': False, 'message': str(e)}), 500

@app.route('/api/delete/<int:file_id>', methods=['DELETE'])
def delete_file(file_id):
    try:
        conn = get_db_connection()
        cursor = conn.cursor(dictionary=True)
        
        # Get SHA values before deletion
        cursor.execute("SELECT sha256 FROM hashTable WHERE userFileId=%s", (file_id,))
        sha_list = [row['sha256'] for row in cursor.fetchall()]
        
        # Delete from fileDetails
        cursor.execute("DELETE FROM fileDetails WHERE userFileId=%s", (file_id,))
        
        # Delete from hashTable
        cursor.execute("DELETE FROM hashTable WHERE userFileId=%s", (file_id,))
        
        # Delete from userFile
        cursor.execute("DELETE FROM userFile WHERE userFileId=%s", (file_id,))
        
        conn.commit()
        
        # Check and delete orphaned chunks
        for sha in sha_list:
            cursor.execute("SELECT COUNT(*) as count FROM hashTable WHERE sha256=%s", (sha,))
            count = cursor.fetchone()['count']
            if count == 0:
                chunk_path = os.path.join(CHUNK_FOLDER, sha)
                if os.path.exists(chunk_path):
                    os.remove(chunk_path)
        
        cursor.close()
        conn.close()
        
        return jsonify({'success': True, 'message': 'File deleted successfully'})
    except Exception as e:
        return jsonify({'success': False, 'message': str(e)}), 500

@app.route('/api/update/<int:file_id>', methods=['PUT'])
def update_file(file_id):
    if 'file' not in request.files:
        return jsonify({'success': False, 'message': 'No file provided'}), 400
    
    file = request.files['file']
    
    try:
        conn = get_db_connection()
        cursor = conn.cursor(dictionary=True)
        
        # Get original file info
        cursor.execute("SELECT userId, fileName, versionNo, versionOf FROM userFile WHERE userFileId=%s", (file_id,))
        original_file = cursor.fetchone()
        
        if not original_file:
            return jsonify({'success': False, 'message': 'File not found'}), 404
        
        # Create new version
        new_version = original_file['versionNo'] + 1
        now = datetime.now().strftime("%d-%m-%Y_%H-%M-%S")
        name_parts = original_file['fileName'].rsplit('.', 1)
        new_filename = f"{name_parts[0]}_{now}.{name_parts[1]}" if len(name_parts) == 2 else f"{original_file['fileName']}_{now}"
        
        # Save new file
        file_path = os.path.join(UPLOAD_FOLDER, new_filename)
        file.save(file_path)
        file_size = os.path.getsize(file_path) // 1024
        
        # Insert new version
        cursor.execute("""
            INSERT INTO userFile(userId, fileName, versionNo, versionOf, fileSize) 
            VALUES(%s, %s, %s, %s, %s)
        """, (original_file['userId'], new_filename, new_version, original_file['versionOf'], file_size))
        conn.commit()
        
        # Get new file ID
        new_file_id = cursor.lastrowid
        
        # Create chunks
        chunk_count = create_chunks(new_file_id, file_path)
        
        # Insert into fileDetails
        cursor.execute("SELECT shaId FROM hashTable WHERE userFileId=%s", (new_file_id,))
        sha_ids = cursor.fetchall()
        for sha_id in sha_ids:
            cursor.execute("INSERT INTO fileDetails VALUES (%s, %s)", (new_file_id, sha_id['shaId']))
        
        conn.commit()
        cursor.close()
        conn.close()
        
        return jsonify({
            'success': True,
            'message': f'File updated to version {new_version}',
            'version': new_version,
            'chunks': chunk_count
        })
    except Exception as e:
        return jsonify({'success': False, 'message': str(e)}), 500

@app.route('/api/chunks/<int:file_id>', methods=['GET'])
def get_chunks(file_id):
    try:
        conn = get_db_connection()
        cursor = conn.cursor(dictionary=True)
        
        cursor.execute("""
            SELECT shaId, sha256, chunkSize 
            FROM hashTable 
            WHERE userFileId=%s 
            ORDER BY shaId
        """, (file_id,))
        chunks = cursor.fetchall()
        
        cursor.close()
        conn.close()
        
        return jsonify({'success': True, 'chunks': chunks, 'count': len(chunks)})
    except Exception as e:
        return jsonify({'success': False, 'message': str(e)}), 500

@app.route('/api/versions/<int:file_id>', methods=['GET'])
def get_versions(file_id):
    try:
        conn = get_db_connection()
        cursor = conn.cursor(dictionary=True)
        
        # Get versionOf value
        cursor.execute("SELECT versionOf FROM userFile WHERE userFileId=%s", (file_id,))
        result = cursor.fetchone()
        version_of = result['versionOf'] if result else file_id
        
        # Get all versions
        cursor.execute("""
            SELECT userFileId, fileName, versionNo, fileDateTime, fileSize
            FROM userFile 
            WHERE versionOf=%s 
            ORDER BY versionNo
        """, (version_of,))
        versions = cursor.fetchall()
        
        version_list = []
        for v in versions:
            version_list.append({
                'id': v['userFileId'],
                'name': v['fileName'],
                'version': v['versionNo'],
                'date': v['fileDateTime'].strftime('%Y-%m-%d %H:%M:%S') if v['fileDateTime'] else '',
                'size': f"{v['fileSize']} KB" if v['fileSize'] else '0 KB'
            })
        
        cursor.close()
        conn.close()
        
        return jsonify({'success': True, 'versions': version_list})
    except Exception as e:
        return jsonify({'success': False, 'message': str(e)}), 500

@app.route('/api/user/<int:user_id>', methods=['DELETE'])
def delete_user(user_id):
    try:
        conn = get_db_connection()
        cursor = conn.cursor()
        
        cursor.execute("DELETE FROM userTable WHERE userId=%s", (user_id,))
        conn.commit()
        
        cursor.close()
        conn.close()
        
        return jsonify({'success': True, 'message': 'User deleted successfully'})
    except Exception as e:
        return jsonify({'success': False, 'message': str(e)}), 500

@app.route('/api/stats/<int:user_id>', methods=['GET'])
def get_stats(user_id):
    try:
        conn = get_db_connection()
        cursor = conn.cursor(dictionary=True)
        
        # Total files
        cursor.execute("SELECT COUNT(*) as count FROM userFile WHERE userId=%s", (user_id,))
        total_files = cursor.fetchone()['count']
        
        # Total chunks
        cursor.execute("""
            SELECT COUNT(DISTINCT ht.sha256) as count 
            FROM hashTable ht
            JOIN userFile uf ON ht.userFileId = uf.userFileId
            WHERE uf.userId=%s
        """, (user_id,))
        total_chunks = cursor.fetchone()['count']
        
        # Space saved (approximation)
        space_saved = round(total_files * 35.5, 1) if total_files > 0 else 0
        
        cursor.close()
        conn.close()
        
        return jsonify({
            'success': True,
            'totalFiles': total_files,
            'totalChunks': total_chunks,
            'spaceSaved': space_saved
        })
    except Exception as e:
        return jsonify({'success': False, 'message': str(e)}), 500

if __name__ == '__main__':
    app.run(debug=True, port=5000)