
import exception.InvalidRentException;
import exception.RentNotFoundException;
import model.CorporateRent;
import model.SleepingBag;
import model.PromoCode;
import model.Rent;
import model.UserRent;
import billing.CampingStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import servise.impl.EmailNotification;
import repository.RentRepository;
import java.util.UUID;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BillingTest {

    private CampingStore billing;

    // Этот метод выполняется автоматически ПЕРЕД каждым тестом, создавая чистую базу
    @BeforeEach
    void setUp() {  // update setup
        // Создаем изолированную базу H2 в памяти для каждого теста
        String testDbUrl = "jdbc:h2:mem:testdb_" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1";
        RentRepository repository = new RentRepository(testDbUrl, "sa", "");
        repository.initDatabase(); // Создает таблицы из schema.sql

        billing = new CampingStore(new EmailNotification(), repository);
    }

    @Test
    @DisplayName("1. Расчет цены: аренда палатки Medium + один обычный и один тёплый спальные мешки")
    void shouldCalculatePriceWithOptionsAndPromoCode() {
        // Arrange (Подготовка данных)
        // База: 500 руб., тариф STANDARD (коэф. 1.40) -> 700 руб.
        UserRent sub = UserRent.builder()
                .owner("Иван Иванов")
                .price(500.0)
                .Category("Medium")
                .build();

        // Добавляем 2 опции: 100 + 200 = 300 руб. (Итого до скидки: 700 + 300 = 1000 руб.)
        sub.addBag(SleepingBag.builder().name("Спальный мешок обычный").price(100.0).build());
        sub.addBag(SleepingBag.builder().name("Спальный мешок тёплый").price(200.0).build(), true);

        // Act (Выполнение тестируемого действия)
        double actualPrice = sub.cost();

        // Assert (Проверка результата с допустимой погрешностью 0.01 для double)
        assertEquals(1200.0, actualPrice, 0.01, "Итоговая цена должна учитывать оба спальных мешка и размер палатки");
    }

    @Test
    @DisplayName("2. Исключение: отрицательная цена при создании подписки")
    void shouldThrowExceptionWhenPriceIsNegative() {
        // Arrange
        double invalidPrice = -150.0;

        // Act & Assert (Для проверки исключений действие оборачивается внутрь assertThrows)
        assertThrows(InvalidRentException.class, () -> {
            new UserRent("Анна Смирнова", invalidPrice, "Small");
        }, "Создание подписки с отрицательной ценой должно вызывать InvalidSubscriptionException");
    }

    @Test
    @DisplayName("3. Исключение: попытка оплаты несуществующего Email")
    void shouldThrowExceptionWhenEmailNotFound() {
        // Arrange
        String nonExistentEmail = "ghost@sky.ru";

        // Act & Assert
        assertThrows(RentNotFoundException.class, () -> {
            billing.processPaymentByEmail(nonExistentEmail);
        }, "Оплата по отсутствующему в базе email должна выбрасывать SubscriptionNotFoundException");
    }

    @Test
    @DisplayName("4. Stream API: фильтрация VIP-клиентов выше заданного порога")
    void shouldFindOnlyVipClientsAboveThreshold() {
        // Arrange
        // Клиент 1: BASIC 300 руб. (чек = 300.0) -> НЕ VIP
        Rent regularUser = new UserRent("Обычный Клиент", 300.0, "Small");
        // Клиент 2: PREMIUM 800 руб. (800 * 1.90 = 1520.0) -> VIP
        Rent vipUser = new UserRent("VIP Клиент", 800.0, "Large");
        // Клиент 3: Корпоративный, 5 лицензий по 400 руб. (чек = 2000.0) -> VIP
        Rent corpUser = new CorporateRent("ООО Тмыв денег", 400.0, "Small", 5);

        try {
            billing.registerRent("user1@test.ru", regularUser);
            billing.registerRent("user2@test.ru", vipUser);
            billing.registerRent("corp@test.ru", corpUser);
        } catch (Exception e) {
            System.out.println("Ошибка: " + e.getMessage());

            // Act (Ищем клиентов с чеком строго больше 1000 руб.)
            List<Rent> vipClients = billing.findVipClients(1000.0);

            // Assert
            assertEquals(2, vipClients.size(), "В списке должно быть ровно 2 VIP-клиента");
            assertFalse(vipClients.contains(regularUser), "Обычный клиент с чеком 300 руб. не должен попасть в VIP");
            assertTrue(vipClients.contains(vipUser), "VIP-клиент должен быть в списке");
        }

    }
    @Test
    @DisplayName("5. Stream API: подсчет общей прогнозируемой выручки")
    void shouldCalculateTotalRevenueCorrectly() {
        // Arrange
        // Подписка 1: BASIC 400 руб. -> 400.0
        Rent sub1 = new UserRent("Клиент 1", 400.0, "Small");
        // Подписка 2: BASIC 500 руб. + опция 100 руб. -> 600.0
        Rent sub2 = new UserRent("Клиент 2", 500.0, "Small");
        sub2.addBag(new SleepingBag(100.0, "Спальный мешок", false));

        try {
            billing.registerRent("a@test.ru", sub1);
            billing.registerRent("b@test.ru", sub2);
        } catch (Exception e) {
            System.out.println("Ошибка: " + e.getMessage());

            // Act
            double totalRevenue = billing.calculateTotalRevenue();

            // Assert (Ожидаем 400.0 + 600.0 = 1000.0)
            assertEquals(1000.0, totalRevenue, 0.01, "Общая выручка должна быть равна сумме чеков всех подписок");

        }
    }


}
