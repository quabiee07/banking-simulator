package com.example.banking_simulator.controllers;

import com.example.banking_simulator.MainApp;
import com.example.banking_simulator.exceptions.ValidationException;
import com.example.banking_simulator.models.Account;
import com.example.banking_simulator.services.AtmService;
import com.example.banking_simulator.services.InputValidator;
import com.example.banking_simulator.util.BackgroundTasks;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.Optional;

public class LoginController {

    private final Stage stage;
    private final AtmService atmService = new AtmService();

    private final TextField accountField = new TextField();
    private final PasswordField pinField = new PasswordField();
    private final Button loginButton = new Button("Login");
    private final ProgressIndicator progress = new ProgressIndicator();
    private final Label statusLabel = new Label();
    private final VBox root;

    public LoginController(Stage stage) {
        this.stage = stage;
        this.root = buildView();
    }

    public Parent getView() {
        return root;
    }

    private VBox buildView() {
        Label title = new Label("Kingsley Bank");
        title.getStyleClass().add("title");
        Label subtitle = new Label("ATM Banking Simulator — for fictional test accounts only");
        subtitle.getStyleClass().add("subtitle");

        accountField.setPromptText("e.g. 100200300401");
        pinField.setPromptText("4–6 digit PIN");

        GridPane form = new GridPane();
        form.setHgap(10);
        form.setVgap(12);
        form.add(new Label("Account number"), 0, 0);
        form.add(accountField, 1, 0);
        form.add(new Label("PIN"), 0, 1);
        form.add(pinField, 1, 1);
        form.setAlignment(Pos.CENTER);

        loginButton.setDefaultButton(true);   // Enter key logs in
        loginButton.getStyleClass().add("primary");
        loginButton.setPrefWidth(140);
        loginButton.setOnAction(e -> handleLogin());

        progress.setVisible(false);
        progress.setPrefSize(24, 24);
        HBox actions = new HBox(12, loginButton, progress);
        actions.setAlignment(Pos.CENTER);

        statusLabel.setWrapText(true);
        statusLabel.setMaxWidth(380);

        Hyperlink newWindow = new Hyperlink("Open another ATM window");
        newWindow.setOnAction(e -> MainApp.openAtmWindow(new Stage()));

        VBox box = new VBox(16, title, subtitle, form, actions, statusLabel, newWindow);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(32));
        box.getStyleClass().add("login-root");
        return box;
    }

    /** This method runs on the FX thread: it validates locally, then hand DB work to a background Task. */
    private void handleLogin() {
        String accountNumber = accountField.getText();
        String pin = pinField.getText();

        try {
            InputValidator.validateLogin(accountNumber, pin);
        } catch (ValidationException ex) {
            showStatus(ex.getMessage(), "status-failed");
            return;
        }

        setBusy(true);
        showStatus("Processing…", "status-processing");

        BackgroundTasks.run(
                () -> atmService.authenticateUser(accountNumber, pin),   // worker thread
                this::onLoginResult,                                 // FX thread
                msg -> {                                             // FX thread
                    setBusy(false);
                    showStatus(msg, "status-failed");
                });
    }


    private void onLoginResult(Optional<Account> result) {
        setBusy(false);
        if (result.isPresent()) {
            pinField.clear();
            MainApp.showDashboard(stage, result.get());
        } else {
            pinField.clear();
            // Same message whether the account or the PIN is wrong; no account details revealed
            showStatus("Invalid account number or PIN. Please try again.", "status-failed");
            pinField.requestFocus();
        }
    }

    private void setBusy(boolean busy) {
        loginButton.setDisable(busy);
        accountField.setDisable(busy);
        pinField.setDisable(busy);
        progress.setVisible(busy);
    }

    private void showStatus(String text, String styleClass) {
        statusLabel.getStyleClass().removeAll("status-processing", "status-success", "status-failed");
        statusLabel.getStyleClass().add(styleClass);
        statusLabel.setText(text);
    }
}
