package com.fastfood.dao;

import com.fastfood.model.ActivityLog;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Reads and writes the activity_logs audit trail. */
public class ActivityLogDao {
    // Times are stored in UTC and shown in the computer's local time.
    private static final String SELECT_SQL =
            "SELECT id, user_id, action_type, description, " +
            "datetime(timestamp, 'localtime') AS local_time FROM activity_logs ";
    private static final String NEWEST_FIRST = "ORDER BY timestamp DESC, id DESC";

    /** Records one action performed by the given user. */
    public void logAction(int userId, String actionType, String description) {
        String sql = "INSERT INTO activity_logs (user_id, action_type, description) VALUES (?, ?, ?)";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            statement.setString(2, actionType);
            statement.setString(3, description);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DaoException("Could not record activity: " + e.getMessage(), e);
        }
    }

    public List<ActivityLog> getAllLogs() {
        return queryLogs(SELECT_SQL + NEWEST_FIRST, null);
    }

    public List<ActivityLog> getLogsByUserId(int userId) {
        return queryLogs(SELECT_SQL + "WHERE user_id = ? " + NEWEST_FIRST, userId);
    }

    /** Deletes every log entry and returns how many were removed. */
    public int clearLogs() {
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM activity_logs")) {
            return statement.executeUpdate();
        } catch (SQLException e) {
            throw new DaoException("Could not clear logs: " + e.getMessage(), e);
        }
    }

    private List<ActivityLog> queryLogs(String sql, Integer userId) {
        List<ActivityLog> logs = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            if (userId != null) {
                statement.setInt(1, userId);
            }
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    logs.add(new ActivityLog(
                            result.getInt("id"),
                            result.getInt("user_id"),
                            result.getString("action_type"),
                            result.getString("description"),
                            result.getString("local_time")));
                }
            }
        } catch (SQLException e) {
            throw new DaoException("Could not load logs: " + e.getMessage(), e);
        }
        return logs;
    }
}
