package com.chainlock.service;
import com.chainlock.db.*;
import java.sql.*;

public final class DemoTamperService {
    private final Database db;
    private final DemoToolsDao dao;
    public DemoTamperService(Database db) { this.db=db; dao=new DemoToolsDao(db); }
    public void simulate(long id) throws SQLException { edit(id,false); }
    public void restore(long id) throws SQLException { edit(id,true); }
    private void edit(long id, boolean restore) throws SQLException {
        try (var c=db.open()) {
            c.setAutoCommit(false);
            try {
                if (!dao.isDemo(c,id)) throw new SQLException("Demo tools are available for the bundled demo case only.");
                var backup=dao.backup(c,id);
                if (restore) {
                    if (backup.isEmpty()) throw new SQLException("There is no simulated edit to restore.");
                    var b=backup.get();
                    dao.change(c,id,b.rowId(),b.changed(),b.original());
                    dao.clear(c,id);
                } else {
                    if (backup.isPresent()) throw new SQLException("Restore the previous simulated edit first.");
                    var rows=dao.rows(c,id);
                    if (rows.size()<3) throw new SQLException("At least three custody links are required.");
                    var row=rows.get(2);
                    String changed=row.actor()+" [simulated edit]";
                    dao.save(c,id,new DemoToolsDao.Backup(row.id(),row.actor(),changed));
                    dao.change(c,id,row.id(),row.actor(),changed);
                }
                c.commit();
            } catch (SQLException | RuntimeException e) { c.rollback(); throw e; }
        }
    }
}

