package Project;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Scanner;

public class mainFile {

    public static connectionDatabase con = new connectionDatabase();
    public static Scanner sc = new Scanner(System.in);
    public static String username;
    public static int userId;

    public static void main(String[] args) throws Exception {

        System.out.print("ENTER USERNAME: ");
        username = sc.next();
        System.out.print("ENTER PASSWORD: ");
        String password = sc.next();

        Login login = new Login();
        if (login.checkLog(username, password)) {
            PreparedStatement pstmt = con.getConnect().prepareStatement(
                    "SELECT userId FROM userTable WHERE userName=?");
            pstmt.setString(1, username);
            ResultSet rs = pstmt.executeQuery();
            if (rs.next()) {
                userId = rs.getInt(1);
            }
            userMenu();
        } else {
            System.out.println("Invalid credentials. Do you want to register? (1=Yes, 0=No)");
            int ch = sc.nextInt();
            if (ch == 1) {
                System.out.print("Enter Name: ");
                String name = sc.next();
                System.out.print("Enter Password: ");
                String pass = sc.next();
                System.out.print("Enter Email: ");
                String email = sc.next();
                PreparedStatement pstmt = con.getConnect().prepareStatement(
                        "INSERT INTO userTable(userName, passwords, emailId) VALUES(?, ?, ?)");
                pstmt.setString(1, name);
                pstmt.setString(2, pass);
                pstmt.setString(3, email);
                pstmt.executeUpdate();

                PreparedStatement pstmt2 = con.getConnect().prepareStatement(
                        "SELECT userId FROM userTable WHERE userName=?");
                pstmt2.setString(1, name);
                ResultSet rs2 = pstmt2.executeQuery();
                if (rs2.next()) {
                    userId = rs2.getInt(1);
                }
                userMenu();
            } else {
                System.out.println("Thank you!");
            }
        }
    }

    public static void userMenu() throws Exception {
        boolean exit = false;
        while (!exit) {
            System.out.println("\nWelcome " + username);
            System.out.println("Select Option:\n1.Upload\n2.Download\n3.Delete File\n4.Update File\n5.Exit");
            int ch = sc.nextInt();
            switch (ch) {
                case 1 -> uploadFile.insertIntoUserFile(userId);
                case 2 -> {
                    int fileId = selectFile();
                    if (fileId != -1) downloadFile.download(fileId);
                }
                case 3 -> {
                    int fileId = selectFile();
                    if (fileId != -1) deleteData.deleteFile(fileId);
                }
                case 4 -> {
                    int fileId = selectFile();
                    if (fileId != -1) UpdateFile.update(fileId);
                }
                case 5 -> exit = true;
                default -> System.out.println("Invalid choice!");
            }
        }
        System.out.println("Exiting...");
    }

    // Method to show user files and select one
    public static int selectFile() throws Exception {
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
            return -1;
        }

        System.out.print("Enter File ID to select: ");
        return sc.nextInt();
    }
}
