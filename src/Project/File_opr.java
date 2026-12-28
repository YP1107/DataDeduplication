package Project;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;

public class File_opr {

    // ✅ Create a file chunk
    public static void createFile(int fileId, String chunkData, String sha256) throws IOException {
        File folder = new File("file_chunks");
        if (!folder.exists()) {
            folder.mkdir();
        }

        File file = new File(folder, sha256 + ".txt");
        if (!file.exists()) {
            try (FileWriter writer = new FileWriter(file)) {
                writer.write(chunkData);
            }
        }
    }

    // ✅ Delete a chunk file
    public void deleteFile(String sha) {
        File file = new File("file_chunks/" + sha + ".txt");
        if (file.exists()) {
            file.delete();
        }
    }

    // ✅ Combine SHA chunks into one file when downloading
    public static void createOriginal(String[] shaArray, String fileName) throws IOException {
        File downloadFolder = new File("download");
        if (!downloadFolder.exists()) {
            downloadFolder.mkdir();
        }

        File outFile = new File(downloadFolder, fileName);
        try (FileWriter writer = new FileWriter(outFile)) {
            for (String sha : shaArray) {
                File chunkFile = new File("file_chunks/" + sha + ".txt");
                if (chunkFile.exists()) {
                    java.util.Scanner sc = new java.util.Scanner(chunkFile);
                    while (sc.hasNextLine()) {
                        writer.write(sc.nextLine() + "\n");
                    }
                    sc.close();
                }
            }
        }
    }
}
