import billing.CampingStore;
//import exception.InvalidSubscriptionException;
import repository.RentRepository;
import exception.RentNotFoundException;
import model.CorporateRent;
import model.SleepingBag;
import model.PromoCode;
import model.Rent;
import model.UserRent;
import net.datafaker.Faker;
import servise.NotificationService;
import servise.impl.EmailNotification;

import java.util.List;
import java.util.Locale;
//import java.util.Map;

import java.io.PrintStream; // for UTF-8 // костыль
import java.nio.charset.StandardCharsets; // for UTF-8 // костыль

public class Main {
    // Файловая база H2: данные сохранятся на диске после остановки программы
    private static final String JDBC_URL = "jdbc:h2:./data/basecamp_db";
    private static final String DB_USER = "sa";
    private static final String DB_PASSWORD = "";

    public static void main(String[] args) {


        // 1. Инициализируем репозиторий и создаем таблицы
        RentRepository repository = new RentRepository(JDBC_URL, DB_USER, DB_PASSWORD);
        repository.initDatabase();

        NotificationService emailService = new EmailNotification();
        CampingStore billing = new CampingStore(emailService, repository);

        // 2. ПЕРВЫЙ ЗАПУСК: Генерируем 30 пользователей в БД.
        // ВТОРОЙ ЗАПУСК: Закомментируйте строчку ниже, чтобы доказать чтение из файла БД!
        if (billing.getTotalSubscriptionsCount() == 0) {
            generateTestUsers(billing, 30);
        } else {
            System.out.println("[Система] Данные успешно загружены из существующего файла БД H2.");
        }

        // 3. Читаем аналитику из БД через Stream API
        System.out.println("\n=== СТАТИСТИКА ИЗ БАЗЫ ДАННЫХ H2 ===");
        System.out.println("Всего подписок в БД: " + billing.getTotalSubscriptionsCount());
        System.out.println("Общая прогнозируемая выручка: " + billing.calculateTotalRevenue() + " руб.");
        System.out.println("Количество PREMIUM подписок: " + billing.countByPlan("PREMIUM"));

        List<Rent> vipClients = billing.findVipClients(1000.0);
        System.out.println("VIP-клиентов (чек > 1000 руб.): " + vipClients.size());
        vipClients.stream()
                .limit(5)
                .forEach(rent -> System.out.printf("  * %s [%s] — %.2f руб. (опций: %d)%n",
                        rent.getOwner(), rent.getCategory(), rent.getPrice(), rent.getIsSleepingBag().size()));

        // 4. Проверка обработки исключения при поиске в БД
        System.out.println("\n=== ПРОВЕРКА ПОИСКА НЕСУЩЕСТВУЮЩЕГО КЛИЕНТА ===");
        try {
            billing.processPaymentByEmail("unknown_client@sky.ru");
        } catch (RentNotFoundException e) {
            System.out.println("[Перехвачено исключение]: " + e.getMessage());
        }

        // 5. Вывод всех записей из базы данных для визуальной проверки
        System.out.println("\n=== ПОЛНЫЙ СПИСОК ПОДПИСОК В БД H2 ===");
        repository.findAll().forEach(System.out::println);

        // 6. ДЕМОНСТРАЦИЯ РАССЫЛКИ (первые 10 клиентов)
        System.out.println("\n=== РАССЫЛКА EMAIL И SMS (первые 10 клиентов) ===");
        servise.impl.SmsNotification smsService = new servise.impl.SmsNotification();
        servise.impl.EmailNotification emailNotifier = new servise.impl.EmailNotification();

        repository.findAll().stream()
                .limit(10)
                .forEach(rent -> {
                    String message = String.format("Счет оплачен. Тариф [%s]. Спасибо, что выбрали нас!", rent.getCategory());
                    // Отправляем SMS на телефон из базы
                    smsService.sendNotification(message, rent.getPhone());
                    // Отправляем Email (если email есть в объекте, либо просто заглушку)
                    emailNotifier.sendNotification(message, "client@example.com");
                });

    }

    private static void generateTestUsers(CampingStore billing, int count) {
        Faker faker = new Faker(new Locale("ru"));
        String[] plans = {"Small", "Medium", "Large"};
        String[] availableOptions = {"Спальный мешок",};
        for (int i = 0; i < count; i++) {
            // Добавляем индекс i в начало, чтобы гарантировать 100% уникальность ключей в HashMap
            String email = faker.internet().emailAddress();
            String name = faker.name().fullName();
            String plan = plans[faker.random().nextInt(plans.length)];
            double basePrice = faker.number().randomDouble(2, 200, 600);
            Rent sub;
            String phone = faker.phoneNumber().phoneNumber();
            // Каждый 5-й клиент — корпоративный (демонстрация @SuperBuilder)
            if (i % 5 == 0) {
                sub = CorporateRent.builder()
                        .owner(faker.company().name())
                        .price(basePrice)
                        .Category(plan)
                        .orders(faker.number().numberBetween(2, 15))
                        .phone(phone)
                        .build();
            } else {
                sub = UserRent.builder()
                        .owner(name)
                        .price(basePrice)
                        .Category(plan)
                        .phone(phone)
                        .build();
                // Добавляем от 1 до 3 случайных опций (Option)
                int optionsCount = faker.number().numberBetween(1, 4);
                for (int j = 0; j < optionsCount; j++) {

                    double optPrice = faker.number().numberBetween(50, 150);
                    if (faker.bool().bool()) {
                        sub.addBag(SleepingBag.builder()
                                .name("Спальный мешок")
                                .price(optPrice)
                                .build());
                    }
                    else{
                        sub.addBag(SleepingBag.builder()
                                .name("Теплый спальный мешок")
                                .price(optPrice)
                                .build(),true);
                    }
                }
            }
            try {
                billing.registerRent(email, sub);
            } catch (Exception e) {
                System.out.println("Ошибка: " + e.getMessage() + " " + email);
            }
        }
    }
}
