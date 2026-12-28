package Project;

import java.io.File;
import java.io.FileInputStream;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

public class sha256hash {

    public static connectionDatabase con = new connectionDatabase();

    public static void createChunks(int fileId, String filePath) throws Exception {
        File file = new File(filePath);
        FileInputStream fis = new FileInputStream(file);
        byte[] buffer = new byte[1024];
        int bytesRead;

        while ((bytesRead = fis.read(buffer)) != -1) {
            byte[] chunkData = buffer;
            if (bytesRead < buffer.length) {
                chunkData = new byte[bytesRead];
                System.arraycopy(buffer, 0, chunkData, 0, bytesRead);
            }

            String sha = sha256hash.getHash256(chunkData);

            Connection connection = con.getConnect();

            // Check if SHA already exists
            PreparedStatement psCheck = connection.prepareStatement(
                "SELECT shacount FROM shaTable WHERE sha256Value=?"
            );
            psCheck.setString(1, sha);
            ResultSet rs = psCheck.executeQuery();

            if (rs.next()) {
                // SHA exists, increment shacount
                int count = rs.getInt("shacount") + 1;
                PreparedStatement updateCount = connection.prepareStatement(
                    "UPDATE shaTable SET shacount=? WHERE sha256Value=?"
                );
                updateCount.setInt(1, count);
                updateCount.setString(2, sha);
                updateCount.executeUpdate();
            } else {
                // SHA doesn't exist, insert new row
                PreparedStatement insertSHA = connection.prepareStatement(
                    "INSERT INTO shaTable(sha256Value, shacount) VALUES(?, 1)"
                );
                insertSHA.setString(1, sha);
                insertSHA.executeUpdate();
            }

            // Save chunk to filesystem
            File chunkFile = new File("chunks/" + sha);
            if (!chunkFile.exists()) {
                java.nio.file.Files.write(chunkFile.toPath(), chunkData);
            }

            rs.close();
            psCheck.close();
        }

        fis.close();
        System.out.println("Chunks created successfully for fileId: " + fileId);
    }
}
