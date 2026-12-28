package Project;

import java.sql.PreparedStatement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Scanner;

public class UpdateFile {

    public static connectionDatabase con = new connectionDatabase();
    public static RetrieveIDs rid = new RetrieveIDs();
    public static UpdateFileLength fileLen = new UpdateFileLength();
    public static Scanner sc = new Scanner(System.in);

    public static void update(int userId) throws Exception {
        System.out.println("Enter the name of the file to update: ");
        String fileName = sc.nextLine();
        int fileId = rid.retrieveFileId(userId, fileName);

        if (fileId == 0) {
            System.out.println("File not found!");
            return;
        }

        int versionNo = rid.getVersionNo(fileId);
        int newVersion = versionNo + 1;

        LocalDateTime now = LocalDateTime.now();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd-MM-yyyy_HH-mm-ss");
        String formattedDate = now.format(formatter);

        String[] parts = fileName.split("\\.");
        String newFileName = parts[0] + "_" + formattedDate + "." + parts[1];

        PreparedStatement pstmt = con.getConnect().prepareStatement(
                "INSERT INTO userFile(userId, fileName, versionNo, versionOf) VALUES(?, ?, ?, ?)");
        pstmt.setInt(1, userId);
        pstmt.setString(2, newFileName);
        pstmt.setInt(3, newVersion);
        pstmt.setInt(4, fileId);
        pstmt.executeUpdate();

        int versionId = rid.retrieveVersionId(fileId, newVersion);
        createChunk d = new createChunk();
        d.createChunks(versionId, "File/" + fileName);

        fileLen.LengthOfOriginalFile(versionId, fileName);
        String[] shaValue = rid.retrieveShaValue(versionId);
        fileLen.LengthOfChunkFile(shaValue);

        System.out.println("File updated successfully with version " + newVersion);
    }
}
