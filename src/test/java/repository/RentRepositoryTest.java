package repository;

import billing.CampingStore;
import exception.RentNotFoundException;
import model.CorporateRent;
import model.SleepingBag;
import model.PromoCode;
import model.Rent;
import model.UserRent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import servise.impl.EmailNotification;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.*;

class RentRepositoryTest {

    private static final String TEST_JDBC_URL = "jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1";
    private RentRepository repository;
    private CampingStore billing;

    @BeforeEach
    void setUp() throws Exception {
        repository = new RentRepository(TEST_JDBC_URL, "sa", "");
        repository.initDatabase();

        // Очищаем таблицы перед каждым тестом для полной изоляции
        try (Connection conn = DriverManager.getConnection(TEST_JDBC_URL, "sa", "");
             Statement stmt = conn.createStatement()) {
            stmt.execute("DELETE FROM sleeping_bags");
            stmt.execute("DELETE FROM rents");
        }

        billing = new CampingStore(new EmailNotification(), repository);
    }

    @Test
    @DisplayName("Полный цикл Save & Load: сохранение UserRent с опциями и промокодом")
    void shouldSaveAndLoadUserRentWithOptionsAndPromo() {
        // Arrange
        String email = "ivan@rent.ru";
        // 500 * 1.4 (STANDARD) = 700 + 100 + 200 = 1000. Скидка 20% -> 800.0
        UserRent originalRent = UserRent.builder()
                .owner("Иван Петров")
                .price(500.0)
                .Category("Medium")
                .build();
        originalRent.addBag(new SleepingBag(100.0, "Bag1", false));
        originalRent.addBag(new SleepingBag(200.0, "Bag2", false));

        double expectedPrice = originalRent.cost();

        // Act
        billing.registerRent(email, originalRent);
        Rent loadedSub = repository.findByEmail(email);

        // Assert
        assertNotNull(loadedSub, "Подписка должна быть найдена в БД");
        assertInstanceOf(UserRent.class, loadedSub, "Тип восстановленного объекта должен быть UserRent");
        assertEquals("Иван Петров", loadedSub.getOwner());
        assertEquals(2, loadedSub.getIsSleepingBag().size(), "Должны загрузиться обе опции из второй таблицы");
        assertEquals(expectedPrice, loadedSub.cost(), 0.01, "Расчетная цена после загрузки из БД должна совпадать с исходной");
    }

    @Test
    @DisplayName("Сохранение и загрузка CorporateRent с учетом лицензий и опций")
    void shouldSaveAndLoadCorporateRent() {
        // Arrange
        String email = "corp@vector.ru";
        // (400 * 1.0 + 50) * 4 лицензии = 1800.0
        CorporateRent corpSub = CorporateRent.builder()
                .owner("ООО Вектор")
                .price(400.0)
                .Category("Small")
                .orders(4)
                .build();
        corpSub.addBag(new SleepingBag(100.0, "Bag3", false));

        // Act
        billing.registerRent(email, corpSub);
        Rent loaded = repository.findByEmail(email);

        // Assert
        assertNotNull(loaded);
        assertInstanceOf(CorporateRent.class, loaded);
        assertEquals(4, ((CorporateRent) loaded).getOrders());
        assertEquals(2000.0, loaded.cost(), 0.01);
    }

    @Test
    @DisplayName("Выброс RentNotFoundException при поиске несуществующего email в БД")
    void shouldThrowExceptionWhenEmailNotInDatabase() {
        assertThrows(RentNotFoundException.class, () -> {
            billing.processPaymentByEmail("missing@sky.ru");
        });
    }
}
