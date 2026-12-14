package com.fastfood.ui;

import com.fastfood.dao.ActivityLogDao;
import com.fastfood.dao.DaoException;
import com.fastfood.dao.UserDao;
import com.fastfood.model.ActivityLog;
import com.fastfood.model.Role;
import com.fastfood.model.User;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;

/** Admin console: view, approve and update accounts. */
public class AdminMenu extends RoleMenu {
    private static final String ROW_FORMAT = "| %-5s | %-15s | %-12s | %-10s |%n";
    private static final String BORDER = "+-------+-----------------+--------------+------------+";

    private static final String LOG_FORMAT = "| %-5s | %-8s | %-18s | %-35s | %-20s |%n";
    private static final String LOG_BORDER = "+" + "-".repeat(7) + "+" + "-".repeat(10) + "+"
            + "-".repeat(20) + "+" + "-".repeat(37) + "+" + "-".repeat(22) + "+";

    private final ActivityLogDao logDao = new ActivityLogDao();

    public AdminMenu(UserDao userDao, Scanner scanner, User user) {
        super(userDao, scanner, user);
    }

    @Override
    protected String title() {
        return "Admin Menu";
    }

    @Override
    public void start() {
        boolean loggedIn = true;
        while (loggedIn) {
            System.out.println("\n--- " + title() + " ---");
            System.out.println("1. View All System Users");
            System.out.println("2. View Pending Registrations");
            System.out.println("3. Approve User Account");
            System.out.println("4. Update User");
            System.out.println("5. View System Audit Logs");
            System.out.println("6. Logout");
            System.out.print("Choose an option: ");
            try {
                switch (scanner.nextLine().trim()) {
                    case "1" -> viewAllUsers();
                    case "2" -> viewPendingUsers();
                    case "3" -> approveUser();
                    case "4" -> updateUser();
                    case "5" -> auditLogMenu();
                    case "6" -> {
                        loggedIn = false;
                        System.out.println("Logged out successfully.");
                    }
                    default -> System.out.println("Invalid choice. Please try again.");
                }
            } catch (DaoException e) {
                System.out.println(e.getMessage());
            }
        }
    }

    private void viewAllUsers() {
        System.out.println("\n--- All System Users ---");
        printUserTable(userDao.getAllUsers());
    }

    private void viewPendingUsers() {
        System.out.println("\n--- Pending Registrations ---");
        printUserTable(userDao.getPendingUsers());
    }

    private void approveUser() {
        System.out.println("\n--- Approve User Account ---");
        List<User> pending = userDao.getPendingUsers();
        if (pending.isEmpty()) {
            System.out.println("No pending accounts to approve.");
            return;
        }
        printUserTable(pending);

        while (true) {
            int id = readIntInput("Enter User ID to approve (0 to cancel): ");
            if (id == 0) {
                System.out.println("Approval cancelled.");
                return;
            }
            User target = findUser(pending, id);
            if (target == null) {
                System.out.println("User ID " + id + " is not in the pending list. Try again.");
                continue;
            }
            if (userDao.approveUser(id)) {
                System.out.println("Success! Account '" + target.username() + "' (ID " + id
                        + ", " + target.roles() + ") is now APPROVED.");
                logDao.logAction(user.id(), "USER_APPROVED",
                        "Admin " + user.id() + " approved account for User ID " + id);
            } else {
                System.out.println("Approval failed. The account no longer exists.");
            }
            return;
        }
    }

    private void updateUser() {
        System.out.println("\n--- Update User ---");
        List<User> users = userDao.getAllUsers();
        printUserTable(users);

        User target = null;
        while (target == null) {
            int id = readIntInput("Enter User ID to update (0 to cancel): ");
            if (id == 0) {
                System.out.println("Update cancelled.");
                return;
            }
            if (id == user.id()) {
                System.out.println("WARNING: Modifying the currently active admin account is restricted.");
                continue;
            }
            target = findUser(users, id);
            if (target == null) {
                System.out.println("User ID " + id + " does not exist. Try again.");
            }
        }

        System.out.println("Updating '" + target.username() + "' (current role: " + target.roles()
                + ", status: " + target.status() + ")");
        String newRole = readValidRole();
        if (newRole == null) {
            System.out.println("Update cancelled.");
            return;
        }
        String newStatus = readValidStatus();
        if (newStatus == null) {
            System.out.println("Update cancelled.");
            return;
        }

        if (userDao.updateUserRoleAndStatus(target.id(), newRole, newStatus)) {
            System.out.println("Success! Account '" + target.username() + "' (ID " + target.id()
                    + ") is now " + newRole + " / " + newStatus + ".");
            logDao.logAction(user.id(), "USER_UPDATED", "Admin " + user.id() + " changed role of User "
                    + target.id() + " to " + newRole + " (status " + newStatus + ")");
        } else {
            System.out.println("Update failed. The account no longer exists.");
        }
    }

    private void auditLogMenu() {
        while (true) {
            System.out.println("\n--- System Audit Logs ---");
            System.out.println("1. View All System Logs");
            System.out.println("2. Filter Logs by User ID");
            System.out.println("3. Clear Historical Logs");
            System.out.println("0. Back");
            System.out.print("Choose an option: ");
            switch (scanner.nextLine().trim()) {
                case "1" -> printLogTable(logDao.getAllLogs());
                case "2" -> filterLogs();
                case "3" -> clearLogs();
                case "0" -> {
                    return;
                }
                default -> System.out.println("Invalid choice. Please try again.");
            }
        }
    }

    private void filterLogs() {
        int id = readIntInput("Enter User ID (0 to cancel): ");
        if (id != 0) {
            printLogTable(logDao.getLogsByUserId(id));
        }
    }

    private void clearLogs() {
        System.out.print("This permanently deletes all logs. Type YES to confirm (0 to cancel): ");
        if (!scanner.nextLine().trim().equalsIgnoreCase("YES")) {
            System.out.println("Clear cancelled.");
            return;
        }
        int removed = logDao.clearLogs();
        // Keep a trace of who cleared the history.
        logDao.logAction(user.id(), "LOGS_CLEARED",
                "Admin " + user.id() + " cleared " + removed + " log(s)");
        System.out.println("Cleared " + removed + " log(s).");
    }

    private static void printLogTable(List<ActivityLog> logs) {
        if (logs.isEmpty()) {
            System.out.println("No logs to display.");
            return;
        }
        System.out.println(LOG_BORDER);
        System.out.printf(LOG_FORMAT, "ID", "User ID", "Action", "Description", "Timestamp");
        System.out.println(LOG_BORDER);
        for (ActivityLog log : logs) {
            // Long descriptions continue on the next line instead of being cut off.
            String rest = log.description();
            boolean first = true;
            while (first || !rest.isEmpty()) {
                int end = rest.length();
                if (end > 35) {
                    int space = rest.lastIndexOf(' ', 35);
                    end = space > 0 ? space : 35;
                }
                System.out.printf(LOG_FORMAT, first ? log.id() : "", first ? log.userId() : "",
                        first ? log.actionType() : "", rest.substring(0, end),
                        first ? log.timestamp() : "");
                rest = rest.substring(end).trim();
                first = false;
            }
        }
        System.out.println(LOG_BORDER);
        System.out.println(logs.size() + " log(s)");
    }

    /** Keeps asking until a whole number is typed, so letters and symbols cannot crash the app. */
    private int readIntInput(String prompt) {
        while (true) {
            System.out.print(prompt);
            try {
                return Integer.parseInt(scanner.nextLine().trim());
            } catch (NumberFormatException e) {
                System.out.println("Please enter a valid number.");
            }
        }
    }

    /** Returns a valid role name in upper case, or null if the admin typed 0 to cancel. */
    private String readValidRole() {
        while (true) {
            System.out.print("Enter new role (CUSTOMER, CASHIER, KITCHEN, MANAGER, ADMIN) or 0 to cancel: ");
            String input = scanner.nextLine().trim().toUpperCase(Locale.ROOT);
            if (input.equals("0")) {
                return null;
            }
            if (Role.fromString(input) != null) {
                return input;
            }
            System.out.println("Invalid role. Please try again.");
        }
    }

    /** Returns APPROVED or PENDING, or null if the admin typed 0 to cancel. */
    private String readValidStatus() {
        while (true) {
            System.out.print("Enter new status (APPROVED, PENDING) or 0 to cancel: ");
            String input = scanner.nextLine().trim().toUpperCase(Locale.ROOT);
            if (input.equals("0")) {
                return null;
            }
            if (input.equals("APPROVED") || input.equals("PENDING")) {
                return input;
            }
            System.out.println("Invalid status. Please try again.");
        }
    }

    private static User findUser(List<User> users, int id) {
        return users.stream().filter(u -> u.id() == id).findFirst().orElse(null);
    }

    /** Renders any list of users as an aligned, bordered table. */
    private static void printUserTable(List<User> users) {
        if (users.isEmpty()) {
            System.out.println("No users to display.");
            return;
        }
        System.out.println(BORDER);
        System.out.printf(ROW_FORMAT, "ID", "Username", "Role", "Status");
        System.out.println(BORDER);
        for (User u : users) {
            System.out.printf(ROW_FORMAT, u.id(), truncate(u.username(), 15), u.roles(), u.status());
        }
        System.out.println(BORDER);
        System.out.println(users.size() + " user(s)");
    }

    private static String truncate(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max - 3) + "...";
    }
}
