package repository;

import exception.DataAccessException;
import lombok.RequiredArgsConstructor;
import model.CorporateRent;
import model.SleepingBag;
import model.Rent;
import model.UserRent;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@RequiredArgsConstructor
public class RentRepository {
    private final String jdbcUrl;
    private final String user;
    private final String password;

    private Connection getConnection() throws SQLException {
        return DriverManager.getConnection(jdbcUrl, user, password);
    }

    public void initDatabase() {
        try (InputStream is = getClass().getClassLoader().getResourceAsStream("schema.sql")) {
            if (is == null) {
                throw new DataAccessException("Файл schema.sql не найден в папке resources");
            }
            String sqlScript = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))
                    .lines()
                    .collect(Collectors.joining("\n"));
            try (Connection conn = getConnection();
                 Statement stmt = conn.createStatement()) {
                for (String query : sqlScript.split(";")) {
                    if (!query.isBlank()) {
                        stmt.execute(query.trim());
                    }
                }
            }
        } catch (Exception e) {
            throw new DataAccessException("Ошибка при инициализации базы данных");
        }
    }

    public void save(String email, Rent rent) {
        String mergeSubSql = """
                MERGE INTO rents (email, phone, owner_name, rent_type, category, base_price, orders, paid)
                KEY (email)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;
        String deleteOptionsSql = "DELETE FROM sleeping_bags WHERE rent_email = ?";
        String insertOptionSql = "INSERT INTO sleeping_bags (rent_email, bag_name, bag_price) VALUES (?, ?, ?)";

        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement subStmt = conn.prepareStatement(mergeSubSql);
                 PreparedStatement delOptStmt = conn.prepareStatement(deleteOptionsSql);
                 PreparedStatement insOptStmt = conn.prepareStatement(insertOptionSql)) {

                boolean isCorp = rent instanceof CorporateRent;
                int licenses = isCorp ? ((CorporateRent) rent).getOrders() : 1;

                subStmt.setString(1, email);
                subStmt.setString(2, rent.getPhone());
                subStmt.setString(3, rent.getOwner());
                subStmt.setString(4, isCorp ? "CORPORATE" : "USER");
                subStmt.setString(5, rent.getCategory());
                subStmt.setDouble(6, rent.getPrice());
                subStmt.setInt(7, licenses);
                subStmt.setBoolean(8, rent.getPaid());

                subStmt.executeUpdate();

                delOptStmt.setString(1, email);
                delOptStmt.executeUpdate();

                for (SleepingBag option : rent.getIsSleepingBag()) {
                    insOptStmt.setString(1, email);
                    insOptStmt.setString(2, option.getName());
                    insOptStmt.setDouble(3, option.getPrice());
                    insOptStmt.addBatch();
                }
                insOptStmt.executeBatch();

                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            System.out.println(e);
            e.printStackTrace();
            throw new DataAccessException("Ошибка при сохранении подписки для " + email);
        }
    }

    public Rent findByEmail(String email) {
        String selectSubSql = "SELECT * FROM rents WHERE email = ?";

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(selectSubSql)) {

            stmt.setString(1, email);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapRowToRent(conn, rs);
                }
                return null;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при поиске подписки по email: " + email);
        }
    }

    public List<Rent> findAll() {
        String selectAllSql = "SELECT * FROM rents";
        List<Rent> result = new ArrayList<>();

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(selectAllSql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                result.add(mapRowToRent(conn, rs));
            }
            return result;
        } catch (SQLException e) {
            System.out.println(e);
            e.printStackTrace();
            throw new DataAccessException("Ошибка при получении списка всех подписок");

        }
    }

    private Rent mapRowToRent(Connection conn, ResultSet rs) throws SQLException {
        String email = rs.getString("email");
        String phone = rs.getString("phone"); // <--- ДОБАВЛЕНО: читаем телефон
        String ownerName = rs.getString("owner_name");
        String subType = rs.getString("rent_type");
        String planName = rs.getString("category");
        double basePrice = rs.getDouble("base_price");
        int licensesCount = rs.getInt("orders");
        boolean paid = rs.getBoolean("paid");

        Rent rent;
        // Используем билдеры, чтобы передать телефон
        if ("CORPORATE".equalsIgnoreCase(subType)) {
            rent = CorporateRent.builder()
                    .owner(ownerName)
                    .price(basePrice)
                    .Category(planName)
                    .orders(licensesCount)
                    .phone(phone)
                    .paid(paid)
                    .build();
        } else {
            rent = UserRent.builder()
                    .owner(ownerName)
                    .price(basePrice)
                    .Category(planName)
                    .phone(phone)
                    .paid(paid)
                    .build();
        }

        String selectOptionsSql = "SELECT bag_name, bag_price FROM sleeping_bags WHERE rent_email = ?";
        try (PreparedStatement optStmt = conn.prepareStatement(selectOptionsSql)) {
            optStmt.setString(1, email);
            try (ResultSet optRs = optStmt.executeQuery()) {
                while (optRs.next()) {
                    rent.addBag(new SleepingBag(
                            optRs.getDouble("bag_price"),
                            optRs.getString("bag_name"),
                            false
                    ));
                }
            }
        }
        rent.setEmail(email);
        return rent;
    }
}