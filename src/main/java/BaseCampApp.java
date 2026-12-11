import billing.CampingStore;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import repository.RentRepository;
import servise.impl.EmailNotification;
import ui.MainController;

public class BaseCampApp extends Application {

    private static final String JDBC_URL = "jdbc:h2:./data/basecamp_db";
    private static final String DB_USER = "sa";
    private static final String DB_PASSWORD = "";

    private CampingStore billing;

    @Override
    public void init() {
        RentRepository repository = new RentRepository(JDBC_URL, DB_USER, DB_PASSWORD);
        repository.initDatabase();
        this.billing = new CampingStore(new EmailNotification(), repository);
    }

    @Override
    public void start(Stage primaryStage) throws Exception {
        FXMLLoader loader = new FXMLLoader(
                getClass().getResource("/view/main_view.fxml")
        );

        Parent root = loader.load();

        MainController controller = loader.getController();
        controller.setBilling(billing);

        primaryStage.setTitle("BaseCamp — Управление арендами");
        primaryStage.setScene(new Scene(root));
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
