package com.example.banking_simulator;

import com.example.banking_simulator.controllers.DashboardController;
import com.example.banking_simulator.controllers.LoginController;
import com.example.banking_simulator.models.Account;
import javafx.application.Application;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.net.URL;

public class MainApp extends Application {
    private static int windowCount = 0;

    @Override
    public void start(Stage stage) {
        openAtmWindow(stage);
    }
    /** This opens a new, independent ATM window (which is used for the two-window concurrency demo). */
    public static void openAtmWindow(Stage stage) {
        windowCount++;
        stage.setTitle("Campus Bank ATM #" + windowCount + " (Simulation)");
        stage.setMinWidth(560);
        stage.setMinHeight(480);
        showLogin(stage);
        stage.show();
    }

    public static void showLogin(Stage stage) {
        setRoot(stage, new LoginController(stage).getView(), 560, 480);
    }

    public static void showDashboard(Stage stage, Account account) {
        setRoot(stage, new DashboardController(stage, account).getView(), 860, 680);
    }

    private static void setRoot(Stage stage, Parent root, double w, double h) {
        Scene scene = new Scene(root, w, h);
        URL css = MainApp.class.getResource("style.css");
        if (css != null) {
            scene.getStylesheets().add(css.toExternalForm());
        }
        stage.setScene(scene);
        stage.centerOnScreen();
    }
}
