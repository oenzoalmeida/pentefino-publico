package db.migration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import java.sql.SQLException;
import java.util.ArrayList;

public class V2__rename_user_role_to_cliente extends BaseJavaMigration {
    @Override
    public void migrate(Context context) throws SQLException {
        var connection = context.getConnection();
        var roleConstraints = new ArrayList<String>();
        try (var statement = connection.prepareStatement("""
                SELECT tc.constraint_name
                  FROM information_schema.table_constraints tc
                  JOIN information_schema.check_constraints cc
                    ON cc.constraint_catalog = tc.constraint_catalog
                   AND cc.constraint_schema = tc.constraint_schema
                   AND cc.constraint_name = tc.constraint_name
                 WHERE LOWER(tc.table_name) = 'users'
                   AND tc.constraint_type = 'CHECK'
                   AND LOWER(cc.check_clause) LIKE '%role%'
                   AND LOWER(cc.check_clause) NOT LIKE '%is not null%'
                """); var result = statement.executeQuery()) {
            while (result.next()) roleConstraints.add(result.getString(1));
        }

        try (var statement = connection.createStatement()) {
            for (var constraint : roleConstraints) {
                if (!constraint.matches("[A-Za-z0-9_]+")) {
                    throw new SQLException("Nome inesperado de constraint: " + constraint);
                }
                statement.execute("ALTER TABLE users DROP CONSTRAINT \"" + constraint + "\"");
            }
            statement.executeUpdate("UPDATE users SET role = 'CLIENTE' WHERE role = 'USER'");
            statement.execute("ALTER TABLE users ADD CONSTRAINT users_role_check CHECK (role IN ('CLIENTE','ADMIN'))");
        }
    }
}
