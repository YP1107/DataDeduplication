package Project;

import java.sql.*;
import java.util.*;

public class deleteData {

    public static connectionDatabase con = new connectionDatabase();
    public static RetrieveIDs rid = new RetrieveIDs();
    public static File_opr fileop = new File_opr();
    public static Map<String, Integer> mapCountFile = new HashMap<>();

    public static void deleteFile(int userId) throws Exception {
        // Show all files for the user
        PreparedStatement pstmt = con.getConnect().prepareStatement("SELECT userFileId, fileName FROM userFile WHERE userId=?");
        pstmt.setInt(1, userId);
        ResultSet rs = pstmt.executeQuery();

        List<Integer> fileIds = new ArrayList<>();
        List<String> fileNames = new ArrayList<>();

        System.out.println("Files for User:");
        while (rs.next()) {
            int fileId = rs.getInt("userFileId");
            String fileName = rs.getString("fileName");
            fileIds.add(fileId);
            fileNames.add(fileName);
            System.out.println("File ID: " + fileId + " Name: " + fileName);
        }

        if (fileIds.isEmpty()) {
            System.out.println("No files to delete.");
            return;
        }

        // Ask user which file to delete
        Scanner sc = new Scanner(System.in);
        System.out.print("Enter the File ID you want to delete: ");
        int selectedFileId = sc.nextInt();

        if (!fileIds.contains(selectedFileId)) {
            System.out.println("Invalid File ID selected.");
            return;
        }

        // Retrieve SHA info for the selected file
        Integer[] shaId = rid.retrieveShaId(selectedFileId);
        String[] sha256 = rid.retrieveSha(shaId);

        PreparedStatement deleteHashTable = con.getConnect().prepareStatement("DELETE FROM hashTable WHERE userFileId=?");
        PreparedStatement deleteUserFile = con.getConnect().prepareStatement("DELETE FROM userFile WHERE userFileId=?");
        PreparedStatement deleteShaTable = con.getConnect().prepareStatement("DELETE FROM shaTable WHERE sha256Value=?");
        PreparedStatement updateCount = con.getConnect().prepareStatement("UPDATE shaTable SET shacount=? WHERE sha256Value=?");
        PreparedStatement deleteFileDetails = con.getConnect().prepareStatement("DELETE FROM fileDetails WHERE userFileId=?");

        // Delete userFile and fileDetails
        deleteUserFile.setInt(1, selectedFileId);
        deleteUserFile.executeUpdate();

        deleteFileDetails.setInt(1, selectedFileId);
        deleteFileDetails.executeUpdate();

        // Load SHA counts
        PreparedStatement ps = con.getConnect().prepareStatement("SELECT * FROM shaTable");
        ResultSet rsSha = ps.executeQuery();
        while (rsSha.next()) {
            mapCountFile.put(rsSha.getString("sha256Value"), rsSha.getInt("shacount"));
        }

        // Update SHA table and delete physical chunks if needed
        for (String sha : sha256) {
            int count = mapCountFile.getOrDefault(sha, 0);
            if (count <= 1) {
                deleteShaTable.setString(1, sha);
                deleteShaTable.executeUpdate();
                fileop.deleteFile(sha);
            } else {
                updateCount.setInt(1, count - 1);
                updateCount.setString(2, sha);
                updateCount.executeUpdate();
            }
        }

        // Delete hashTable entries
        deleteHashTable.setInt(1, selectedFileId);
        deleteHashTable.executeUpdate();

        System.out.println("File deleted successfully!");
    }
}
