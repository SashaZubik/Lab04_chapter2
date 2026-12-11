package ui;

import billing.CampingStore;
import exception.DataAccessException;
import exception.InvalidEmailException;
import exception.InvalidRentException;
import exception.RentNotFoundException;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import model.CorporateRent;
import model.SleepingBag;
import model.Rent;
import model.UserRent;

import java.util.List;
import java.util.stream.Collectors;

public class MainController {

    @FXML private TableView<Rent> subscriptionsTable;
    @FXML private TableColumn<Rent, Integer> indexCol;
    @FXML private TableColumn<Rent, String> emailCol;
    @FXML private TableColumn<Rent, String> phoneCol;
    @FXML private TableColumn<Rent, String> ownerCol;
    @FXML private TableColumn<Rent, String> typeCol;
    @FXML private TableColumn<Rent, String> planCol;
    @FXML private TableColumn<Rent, Double> priceCol;
    @FXML private TableColumn<Rent, String> optionsCol;
    @FXML private TableColumn<Rent, String> statusCol;

    @FXML private TextField payEmailField;
    @FXML private TextField emailField;
    @FXML private TextField phoneField;
    @FXML private TextField ownerField;
    @FXML private ComboBox<String> typeCombo;
    @FXML private ComboBox<String> planCombo;
    @FXML private TextField priceField;
    @FXML private TextField licensesField;

    @FXML private TextField sleepingBagQuantity;
    @FXML private TextField warmSleepingBagQuantity;

    @FXML private Label totalClientsLabel;
    @FXML private Label totalRevenueLabel;

    private CampingStore billing;
    private final ObservableList<Rent> tableData = FXCollections.observableArrayList();

    public void setBilling(CampingStore billing) {
        this.billing = billing;
        refreshData();
    }

    @FXML
    public void initialize() {
        // 1. Настройка выпадающих списков
        typeCombo.setItems(FXCollections.observableArrayList("USER", "CORPORATE"));
        typeCombo.setValue("USER");
        planCombo.setItems(FXCollections.observableArrayList("Small", "Medium", "Large"));
        planCombo.setValue("Small");

        // Активация поля лицензий только для CORPORATE
        typeCombo.valueProperty().addListener((obs, oldVal, newVal) -> {
            boolean isCorp = "CORPORATE".equals(newVal);
            licensesField.setDisable(!isCorp);
            if (!isCorp) licensesField.setText("1");
        });

        // При клике по строке таблицы подставляем Email в поле оплаты
        subscriptionsTable.getSelectionModel().selectedItemProperty().addListener((obs, oldSel, newSel) -> {
            if (newSel != null && newSel.getEmail() != null) {
                payEmailField.setText(newSel.getEmail());
            }
        });

        indexCol.setStyle("-fx-alignment: CENTER;");
        indexCol.setCellValueFactory(c -> {
            int idx = subscriptionsTable.getItems().indexOf(c.getValue());
            return new SimpleObjectProperty<>(idx + 1);
        });

        // 2. Настройка колонок TableView
        emailCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getEmail()));
        phoneCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPhone()));
        ownerCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getOwner()));
        typeCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue() instanceof CorporateRent ? "Корпоративная" : "Личная"));
        planCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCategory()));
        priceCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().cost()));
        optionsCol.setCellValueFactory(c -> {
            List<SleepingBag> opts = c.getValue().getIsSleepingBag();
            String text = (opts == null || opts.isEmpty())
                    ? "—"
                    : opts.stream().map(SleepingBag::getName).collect(Collectors.joining(", "));
            return new SimpleStringProperty(text);
        });

        statusCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getPaid() ? "Оплачено" : "Не оплачено"
        ));
        statusCol.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String status, boolean empty) {
                super.updateItem(status, empty);
                if (empty || status == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(status);
                    if ("Оплачено".equals(status)) {
                        setStyle("-fx-text-fill: #2e7d32; -fx-font-weight: bold;");
                    } else {
                        setStyle("-fx-text-fill: #c62828;");
                    }
                }
            }
        });

        subscriptionsTable.setItems(tableData);
    }

    @FXML
    private void handleRegister() {
        try {
            String email = emailField.getText().trim();
            String phone = phoneField.getText().trim();
            String owner = ownerField.getText().trim();

            // 1. Проверка на пустоту
            if (email.isEmpty() || phone.isEmpty() || owner.isEmpty()) {
                showAlert(Alert.AlertType.WARNING, "Ошибка ввода",
                        "Поля Email, Телефон и Имя владельца обязательны для заполнения!");
                return;
            }

            // 2. Простая проверка длины телефона
            String phoneRegex = "^(\\+7|8)[\\s\\-(]*\\d{3}[\\s\\-)]*\\d{3}[\\s\\-]*\\d{2}[\\s\\-]*\\d{2}$";

            if (!phone.matches(phoneRegex)) {
                showAlert(Alert.AlertType.WARNING, "Ошибка ввода",
                        "Некорректный номер телефона");
                return; // Прерываем регистрацию
            }

            String type = typeCombo.getValue();
            String plan = planCombo.getValue();
            double basePrice = Double.parseDouble(priceField.getText().trim());

            Rent sub;
            if ("CORPORATE".equals(type)) {
                int licenses = Integer.parseInt(licensesField.getText().trim());
                sub = new CorporateRent(owner, basePrice, plan, licenses);
            } else {
                sub = new UserRent(owner, basePrice, plan);
            }
            sub.setPhone(phone);

            int sleepingBags = Integer.parseInt(sleepingBagQuantity.getText().trim());
            int warmSleepingBags = Integer.parseInt(warmSleepingBagQuantity.getText().trim());

            if (sleepingBags < 0 || warmSleepingBags < 0) {
                showAlert(Alert.AlertType.WARNING, "Ошибка ввода",
                        "Количество товаров не может быть отрицательным!");
                return;
            }
            for (int i = 0; i < sleepingBags; i++) {
                sub.addBag(new SleepingBag(500, "Спальный мешок", false));
            }
            for (int i = 0; i < warmSleepingBags; i++) {
                sub.addBag(new SleepingBag(500, "Спальный мешок", false), true);
            }

            billing.registerRent(email, sub);

            clearForm();
            refreshData();
            showAlert(Alert.AlertType.INFORMATION, "Успех", "Подписка для " + email + " успешно зарегистрирована!");

        } catch (NumberFormatException e) {
            showAlert(Alert.AlertType.WARNING, "Ошибка ввода",
                    "Проверьте корректность цены и количества товаров (должны быть числа).");
        } catch (InvalidRentException | InvalidEmailException | DataAccessException e) {
            showAlert(Alert.AlertType.ERROR, "Ошибка регистрации", e.getMessage());
        } catch (Exception e) {
            // Страховка от любых системных ошибок БД
            showAlert(Alert.AlertType.ERROR, "Системная ошибка", "Что-то пошло не так: " + e.getMessage());
        }
    }

    @FXML
    private void handlePay() {
        try {
            String email = payEmailField.getText().trim();
            if (email.isEmpty()) {
                showAlert(Alert.AlertType.WARNING, "Внимание", "Выберите клиента в таблице или введите Email.");
                return;
            }
            refreshData();
            billing.processPaymentByEmail(email);
            refreshData();
            showAlert(Alert.AlertType.INFORMATION, "Оплата проведена",
                    "Оплата для " + email + " успешно выполнена. Уведомление отправлено!");
        } catch (RentNotFoundException | DataAccessException e) {
            showAlert(Alert.AlertType.ERROR, "Ошибка оплаты", e.getMessage());
        }
    }

    private void refreshData() {
        if (billing == null) return;
        tableData.setAll(billing.getAllSubscriptions());
        totalClientsLabel.setText("Активных клиентов: " + billing.getTotalSubscriptionsCount());
        totalRevenueLabel.setText(String.format("Прогнозируемая выручка: %.2f руб.", billing.calculateTotalRevenue()));
    }

    private void clearForm() {
        emailField.clear();
        phoneField.clear();
        ownerField.clear();
        priceField.clear();
        licensesField.setText("1");
        sleepingBagQuantity.setText("0");
        warmSleepingBagQuantity.setText("0");
    }

    private void showAlert(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}