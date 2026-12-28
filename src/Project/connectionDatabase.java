package Project;

import java.io.FileInputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.Properties;

public class connectionDatabase {
    public Connection con = null;

    public Connection getConnect() throws Exception {
        FileInputStream fin = new FileInputStream("src/dbCred.properties");
        Properties pro = new Properties();
        pro.load(fin);

        String JDBC_DRIVER = pro.getProperty("driver", "com.mysql.cj.jdbc.Driver");
        String DB_URL = pro.getProperty("url", "jdbc:mysql://localhost:3306/deduplication");
        String USER = pro.getProperty("user", "root");
        String PASS = pro.getProperty("pass", "root");

        if(DB_URL.isEmpty() || USER.isEmpty() || PASS.isEmpty()){
            throw new Exception("Database credentials not properly set in dbCred.properties");
        }

        Class.forName(JDBC_DRIVER);
        con = DriverManager.getConnection(DB_URL, USER, PASS);
        return con;
    }
}
