package Project;

import java.io.File;
import java.sql.PreparedStatement;

public class UpdateFileLength {

    public static connectionDatabase con = new connectionDatabase();

    public static void LengthOfOriginalFile(int fileId, String fileName) throws Exception {
        File file = new File("File/" + fileName);
        long size = file.exists() ? file.length() / 1024 : 0;
        PreparedStatement pstmt = con.getConnect().prepareStatement(
                "UPDATE userFile SET fileSize=? WHERE userFileId=?");
        pstmt.setLong(1, size + 1);
        pstmt.setInt(2, fileId);
        pstmt.executeUpdate();
    }

    public static void LengthOfChunkFile(String[] shaList) throws Exception {
        PreparedStatement pstmt = con.getConnect().prepareStatement(
                "UPDATE hashTable SET chunkSize=? WHERE sha256=?");
        for (String sha : shaList) {
            File file = new File("chunks/" + sha);
            long size = file.exists() ? file.length() / 1024 : 0;
            pstmt.setLong(1, size + 1);
            pstmt.setString(2, sha);
            pstmt.addBatch();
        }
        pstmt.executeBatch();
    }
}
