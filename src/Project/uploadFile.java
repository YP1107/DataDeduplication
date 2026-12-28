package Project;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Scanner;

public class uploadFile {

    public static connectionDatabase con = new connectionDatabase();
    public static UpdateFileLength fileLen = new UpdateFileLength();
    public static Scanner sc = new Scanner(System.in);
    public static RetrieveIDs rid = new RetrieveIDs();

    public static void insertIntoUserFile(int userId) throws Exception {
        System.out.println("Enter the name of the file: ");
        String fileName = sc.next();

        int versionNo = 1;
        int versionOf = 0;

        // Check if the file already exists for this user
        PreparedStatement checkStmt = con.getConnect().prepareStatement(
                "SELECT userFileId, versionNo FROM userFile WHERE userId=? AND fileName=?");
        checkStmt.setInt(1, userId);
        checkStmt.setString(2, fileName);
        ResultSet rs = checkStmt.executeQuery();

        if (rs.next()) {
            // File exists, increment version number
            int existingFileId = rs.getInt("userFileId");
            versionNo = rs.getInt("versionNo") + 1;
            versionOf = rs.getInt("userFileId"); // original file reference
        }

        // Insert new file entry
        PreparedStatement pstmt = con.getConnect().prepareStatement(
                "INSERT INTO userFile(userId, fileName, versionNo, versionOf) VALUES(?, ?, ?, ?)",
                PreparedStatement.RETURN_GENERATED_KEYS);
        pstmt.setInt(1, userId);
        pstmt.setString(2, fileName);
        pstmt.setInt(3, versionNo);
        pstmt.setInt(4, versionOf == 0 ? 0 : versionOf);
        pstmt.executeUpdate();

        // Get generated fileId
        ResultSet generatedKeys = pstmt.getGeneratedKeys();
        int fileId = 0;
        if (generatedKeys.next()) {
            fileId = generatedKeys.getInt(1);
        }

        // If first version, set versionOf = fileId
        if (versionOf == 0) {
            PreparedStatement updatePtmt = con.getConnect().prepareStatement(
                    "UPDATE userFile SET versionOf=? WHERE userFileId=?");
            updatePtmt.setInt(1, fileId);
            updatePtmt.setInt(2, fileId);
            updatePtmt.executeUpdate();
        }

        // File size
        fileLen.LengthOfOriginalFile(fileId, fileName);

        // Upload chunks
        createChunk d = new createChunk();
        d.createChunks(fileId, "File/" + fileName);

        // Insert into fileDetails table
        Integer[] shaValue = rid.retrieveShaId(fileId);
        PreparedStatement pstmtFile = con.getConnect().prepareStatement(
                "INSERT INTO fileDetails VALUES (?, ?)");
        for (Integer shaId : shaValue) {
            pstmtFile.setInt(1, fileId);
            pstmtFile.setInt(2, shaId);
            pstmtFile.addBatch();
        }
        pstmtFile.executeBatch();

        // Chunk sizes
        String[] shaString = rid.retrieveShaValue(fileId);
        fileLen.LengthOfChunkFile(shaString);

        System.out.println("File uploaded successfully! Version: " + versionNo);
    }
}
