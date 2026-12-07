package com.javier.dao;

import com.javier.model.Role;
import com.javier.model.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * All SQL queries for the users table. Every query uses PreparedStatement.
 * NOTE: Stores plainPassword directly in password_hash so values are visible in the database.
 * Use only for local testing/debugging—never in production.
 */
public class UserDao {

    public boolean usernameExists(String username) {
        String sql = "SELECT 1 FROM users WHERE username = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            System.out.println("Database error: " + e.getMessage());
            return false;
        }
    }

    /** Saves a new user. Status is always PENDING on registration. */
    public boolean register(String username, String plainPassword, Role role) {
        String sql = "INSERT INTO users (username, password_hash, role, status) VALUES (?, ?, ?, 'PENDING')";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, plainPassword);
            ps.setString(3, role.name());
            return ps.executeUpdate() == 1;
        } catch (SQLException e) {
            System.out.println("Registration failed: " + e.getMessage());
            return false;
        }
    }

    /** Returns the user if the username and password match, otherwise empty. */
    public Optional<User> login(String username, String plainPassword) {
        String sql = "SELECT user_id, username, password_hash, role, status FROM users WHERE username = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String stored = rs.getString("password_hash");
                    if (plainPassword != null && plainPassword.equals(stored)) {
                        return Optional.of(mapUser(rs));
                    }
                }
            }
        } catch (SQLException e) {
            System.out.println("Database error: " + e.getMessage());
        }
        return Optional.empty();
    }

    /** Every registered account, regardless of role or status. */
    public List<User> getAllUsers() {
        String sql = "SELECT user_id, username, password_hash, role, status FROM users ORDER BY user_id";
        return queryUsers(sql, null);
    }

    /** Accounts still waiting for approval, across all roles. */
    public List<User> getPendingUsers() {
        String sql = "SELECT user_id, username, password_hash, role, status FROM users "
                + "WHERE status = ? ORDER BY user_id";
        return queryUsers(sql, "PENDING");
    }

    /**
     * Changes a PENDING account to APPROVED.
     *
     * @return true only if a pending account with that ID existed and was updated
     */
    public boolean approveUser(int userId) {
        String sql = "UPDATE users SET status = 'APPROVED' WHERE user_id = ? AND status = 'PENDING'";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            return ps.executeUpdate() == 1;
        } catch (SQLException e) {
            System.out.println("Approval failed: " + e.getMessage());
            return false;
        }
    }

    /**
     * Changes a user's role and status. Both values are converted to upper case
     * before they reach the database. The table's CHECK constraints reject anything invalid.
     *
     * @return true if exactly one account was updated
     */
    public boolean updateUserRoleAndStatus(int userId, String newRole, String newStatus) {
        String sql = "UPDATE users SET role = ?, status = ? WHERE user_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, newRole.toUpperCase());
            ps.setString(2, newStatus.toUpperCase());
            ps.setInt(3, userId);
            return ps.executeUpdate() == 1;
        } catch (SQLException e) {
            System.out.println("Update failed: " + e.getMessage());
            return false;
        }
    }

    // ---------- helpers ----------

    /** Runs a SELECT that returns user rows. param may be null when the query has no ? placeholder. */
    private List<User> queryUsers(String sql, String param) {
        List<User> users = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (param != null) {
                ps.setString(1, param);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    users.add(mapUser(rs));
                }
            }
        } catch (SQLException e) {
            System.out.println("Database error: " + e.getMessage());
        }
        return users;
    }

    private static User mapUser(ResultSet rs) throws SQLException {
        return new User(
                rs.getInt("user_id"),
                rs.getString("username"),
                rs.getString("password_hash"),
                Role.valueOf(rs.getString("role")),
                rs.getString("status"));
    }
}