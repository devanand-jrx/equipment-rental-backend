package in.tdb.rental.common;

import com.zaxxer.hikari.SQLExceptionOverride;
import java.sql.SQLException;

public class LockTimeoutKeepsConnection implements SQLExceptionOverride {

    private static final int H2_LOCK_TIMEOUT = 50200;

    @java.lang.Override
    public Override adjudicate(SQLException ex) {
        return ex.getErrorCode() == H2_LOCK_TIMEOUT ? Override.DO_NOT_EVICT : Override.CONTINUE_EVICT;
    }
}
