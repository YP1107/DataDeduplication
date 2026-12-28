package Project;

import java.sql.PreparedStatement;
import java.sql.ResultSet;

public class Login {

    public boolean checkLog(String username, String password) throws Exception {
        connectionDatabase con = new connectionDatabase();
        PreparedStatement pstmt = con.getConnect().prepareStatement(
                "SELECT * FROM userTable WHERE userName=? AND passwords=?");
        pstmt.setString(1, username);
        pstmt.setString(2, password);
        ResultSet rs = pstmt.executeQuery();
        return rs.next();
    }
}
