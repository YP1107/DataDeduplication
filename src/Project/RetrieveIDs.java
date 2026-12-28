package Project;

import java.sql.*;
import java.util.ArrayList;

public class RetrieveIDs {

    public connectionDatabase con = new connectionDatabase();

    // List files for a user
    public void listFiles(int userId) throws Exception {
        PreparedStatement pstmt = con.getConnect().prepareStatement(
                "SELECT userFileId, fileName FROM userFile WHERE userId=?");
        pstmt.setInt(1, userId);
        ResultSet rs = pstmt.executeQuery();
        System.out.println("Files for User:");
        boolean hasFiles = false;
        while (rs.next()) {
            hasFiles = true;
            System.out.println("File ID: " + rs.getInt("userFileId") + " Name: " + rs.getString("fileName"));
        }
        if (!hasFiles) {
            System.out.println("No files found!");
        }
    }

    public Integer[] retrieveShaId(int fileId) throws Exception {
        ArrayList<Integer> arr = new ArrayList<>();
        PreparedStatement pstmt = con.getConnect().prepareStatement("SELECT shaId FROM hashTable WHERE userFileId=?");
        pstmt.setInt(1, fileId);
        ResultSet rs = pstmt.executeQuery();
        while (rs.next()) {
            arr.add(rs.getInt(1));
        }
        return arr.toArray(new Integer[0]);
    }

    public String[] retrieveSha(Integer[] shaId) throws Exception {
        ArrayList<String> arr = new ArrayList<>();
        for (Integer id : shaId) {
            PreparedStatement pstmt = con.getConnect().prepareStatement("SELECT sha256 FROM hashTable WHERE shaId=?");
            pstmt.setInt(1, id);
            ResultSet rs = pstmt.executeQuery();
            if (rs.next()) {
                arr.add(rs.getString(1));
            }
        }
        return arr.toArray(new String[0]);
    }

    public int retrieveFileId(int userId, String fileName) throws Exception {
        PreparedStatement pstmt = con.getConnect().prepareStatement(
                "SELECT userFileId FROM userFile WHERE userId=? AND fileName=?");
        pstmt.setInt(1, userId);
        pstmt.setString(2, fileName);
        ResultSet rs = pstmt.executeQuery();
        if (rs.next()) return rs.getInt(1);
        return 0;
    }

    public String[] retrieveShaValue(int fileId) throws Exception {
        ArrayList<String> arr = new ArrayList<>();
        PreparedStatement pstmt = con.getConnect().prepareStatement(
                "SELECT sha256 FROM hashTable WHERE userFileId=?");
        pstmt.setInt(1, fileId);
        ResultSet rs = pstmt.executeQuery();
        while (rs.next()) arr.add(rs.getString(1));
        return arr.toArray(new String[0]);
    }
}
