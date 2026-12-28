package Project;

import java.io.File;
import java.io.FileInputStream;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

public class createChunk {

    public static connectionDatabase con = new connectionDatabase();

    // Constants for CDC configuration
    private static final int MIN_CHUNK_SIZE = 2048;     // 2 KB
    private static final int AVG_CHUNK_SIZE = 8192;     // 8 KB
    private static final int MAX_CHUNK_SIZE = 16384;    // 16 KB
    private static final int MASK = (1 << 13) - 1;      // Mask for boundary detection

    public int createChunks(int fileId, String filePath) throws Exception {
        File file = new File(filePath);
        FileInputStream fis = new FileInputStream(file);
        byte[] fileBytes = fis.readAllBytes();
        fis.close();

        List<byte[]> chunks = contentDefinedChunking(fileBytes);

        int chunkCount = 0;
        Connection connection = con.getConnect();

        for (byte[] chunkData : chunks) {
            String sha = sha256hash.getHash256(chunkData);
            File chunkFile = new File("chunks/" + sha);

            if (!chunkFile.exists()) {
                Files.write(chunkFile.toPath(), chunkData);
            }

            // --- Check shaTable ---
            PreparedStatement psCheck = connection.prepareStatement(
                "SELECT shacount FROM shaTable WHERE sha256Value=?"
            );
            psCheck.setString(1, sha);
            ResultSet rs = psCheck.executeQuery();

            if (rs.next()) {
                int count = rs.getInt("shacount") + 1;
                PreparedStatement updateCount = connection.prepareStatement(
                    "UPDATE shaTable SET shacount=? WHERE sha256Value=?"
                );
                updateCount.setInt(1, count);
                updateCount.setString(2, sha);
                updateCount.executeUpdate();
            } else {
                PreparedStatement insertSHA = connection.prepareStatement(
                    "INSERT INTO shaTable(sha256Value, shacount) VALUES(?, 1)"
                );
                insertSHA.setString(1, sha);
                insertSHA.executeUpdate();
            }

            // --- Insert into hashTable ---
            PreparedStatement hashPs = connection.prepareStatement(
                "INSERT INTO hashTable(userFileId, rollHash, sha256, chunkSize) VALUES(?, ?, ?, ?)"
            );
            hashPs.setInt(1, fileId);
            hashPs.setInt(2, 0); // rollHash optional
            hashPs.setString(3, sha);
            hashPs.setLong(4, chunkData.length);
            hashPs.executeUpdate();

            rs.close();
            psCheck.close();

            chunkCount++;
        }

        System.out.println("FastCDC-style chunking completed. Total chunks: " + chunkCount);
        return chunkCount;
    }

    // Simplified FastCDC algorithm
    private List<byte[]> contentDefinedChunking(byte[] data) {
        List<byte[]> chunks = new ArrayList<>();
        int start = 0;
        int length = data.length;
        int pos = 0;
        int rollingHash = 0;

        while (pos < length) {
            rollingHash = ((rollingHash << 1) + (data[pos] & 0xFF)) & 0xFFFF;

            boolean isBoundary = (rollingHash & MASK) == 0 && (pos - start) >= MIN_CHUNK_SIZE;
            boolean maxReached = (pos - start) >= MAX_CHUNK_SIZE;

            if (isBoundary || maxReached) {
                int chunkLen = pos - start + 1;
                byte[] chunk = new byte[chunkLen];
                System.arraycopy(data, start, chunk, 0, chunkLen);
                chunks.add(chunk);
                start = pos + 1;
                rollingHash = 0;
            }

            pos++;
        }

        if (start < length) {
            byte[] chunk = new byte[length - start];
            System.arraycopy(data, start, chunk, 0, length - start);
            chunks.add(chunk);
        }

        return chunks;
    }
}