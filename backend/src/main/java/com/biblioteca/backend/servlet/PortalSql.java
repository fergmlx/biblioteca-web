package com.biblioteca.backend.servlet;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.*;
import java.util.*;

final class PortalSql {
    static final ObjectMapper JSON = new ObjectMapper();
    private final Connection connection;

    PortalSql(Connection connection) { this.connection = connection; }

    private PreparedStatement prepare(String sql, Object... args) throws SQLException {
        PreparedStatement statement = connection.prepareStatement(sql);
        for (int i = 0; i < args.length; i++) {
            Object value = args[i];
            if (value instanceof String) statement.setObject(i + 1, value, Types.OTHER);
            else statement.setObject(i + 1, value);
        }
        return statement;
    }

    int update(String sql, Object... args) throws SQLException {
        try (var statement = prepare(sql, args)) { return statement.executeUpdate(); }
    }

    String value(String sql, Object... args) throws SQLException {
        try (var statement = prepare(sql, args); var rows = statement.executeQuery()) {
            return rows.next() ? rows.getString(1) : null;
        }
    }

    List<JsonNode> list(String sql, Object... args) throws SQLException {
        List<JsonNode> result = new ArrayList<>();
        try (var statement = prepare("SELECT row_to_json(item) FROM (" + sql + ") item", args);
             var rows = statement.executeQuery()) {
            while (rows.next()) {
                try { result.add(JSON.readTree(rows.getString(1))); }
                catch (java.io.IOException e) { throw new SQLException("Respuesta JSON no válida", e); }
            }
        }
        return result;
    }
}
