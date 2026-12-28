package Project;

import java.util.Scanner;

public class downloadFile {

    public static RetrieveIDs rid = new RetrieveIDs();
    public static Scanner sc = new Scanner(System.in);

    public static void download(int userId) throws Exception {
        // Show files and get fileId
        int fileId = rid.showFiles(userId); // Displays available files for user
        if (fileId == -1) {
            System.out.println("No files available to download.");
            return;
        }

        // Get actual file name
        String fileName = rid.showFilesName(fileId);

        // Get SHA IDs and SHA256 of chunks
        Integer[] shaId = rid.retrieveShaId(fileId);
        String[] sha256 = rid.retrieveSha(shaId);

        // Construct versioned file name: file(v1).txt
        String[] parts = fileName.split("[_.]");
        String finalName = parts[0] + "(v" + rid.getVersionNo(fileId) + ")." + parts[parts.length - 1];

        // Reconstruct original file
        File_opr.createOriginal(sha256, finalName);
    }
}
