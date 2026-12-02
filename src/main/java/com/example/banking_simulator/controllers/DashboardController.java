package com.example.banking_simulator.controllers;

import com.example.banking_simulator.MainApp;
import com.example.banking_simulator.exceptions.ValidationException;
import com.example.banking_simulator.models.Account;
import com.example.banking_simulator.models.Transaction;
import com.example.banking_simulator.models.TransactionResult;
import com.example.banking_simulator.models.TransactionType;
import com.example.banking_simulator.services.AtmService;
import com.example.banking_simulator.services.InputValidator;
import com.example.banking_simulator.util.BackgroundTasks;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * ATM dashboard. Every database call goes through BackgroundTasks.run(...),
 * so the JavaFX Application Thread never blocks on JDBC.
 */
public class DashboardController {

    private static final NumberFormat CURRENCY = NumberFormat.getCurrencyInstance(Locale.CANADA);
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final Stage stage;
    private final AtmService atmService = new AtmService();
    private Account account;

    private final Label balanceLabel = new Label();
    private final TextField amountField = new TextField();
    private final Button depositButton = new Button("Deposit");
    private final Button withdrawButton = new Button("Withdraw");
    private final Button refreshButton = new Button("Refresh Balance");
    private final Button historyButton = new Button("Transaction History");
    private final Button concurrencyButton = new Button("Concurrency Test");
    private final Button logoutButton = new Button("Logout");
    private final ProgressIndicator progress = new ProgressIndicator();
    private final Label statusLabel = new Label("Ready.");
    private final TableView<Transaction> historyTable = new TableView<>();
    private final BorderPane root;

    /**
     * Number of background operations in flight; buttons stay disabled while > 0.
     */
    private int busyCount = 0;

    public DashboardController(Stage stage, Account account) {
        this.stage = stage;
        this.account = account;
        this.root = buildView();
        showBalance(account.balance());
        loadHistory(true);   // initial load, in the background
    }

    public Parent getView() {
        return root;
    }

    private BorderPane buildView() {
        Label name = new Label("Welcome, " + account.customerName());
        name.getStyleClass().add("customer-name");
        Label number = new Label("Account " + account.getMaskedAccountNumber());
        number.getStyleClass().add("subtitle");
        VBox who = new VBox(2, name, number);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        logoutButton.setOnAction(e -> logout());
        HBox header = new HBox(12, who, spacer, logoutButton);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("header");
        header.setPadding(new Insets(16, 20, 16, 20));

        Label balanceCaption = new Label("Current balance");
        balanceCaption.getStyleClass().add("subtitle");
        balanceLabel.getStyleClass().add("balance");
        VBox balanceCard = new VBox(4, balanceCaption, balanceLabel);
        balanceCard.getStyleClass().add("card");

        amountField.setPromptText("Amount, e.g. 50.00");
        amountField.setPrefWidth(180);
        depositButton.getStyleClass().add("primary");
        withdrawButton.getStyleClass().add("primary");
        depositButton.setOnAction(e -> handleTransaction(TransactionType.DEPOSIT));
        withdrawButton.setOnAction(e -> handleTransaction(TransactionType.WITHDRAWAL));
        HBox amountRow = new HBox(10, new Label("Amount $"), amountField, depositButton, withdrawButton);
        amountRow.setAlignment(Pos.CENTER_LEFT);

        refreshButton.setOnAction(e -> refreshBalance(true));
        historyButton.setOnAction(e -> loadHistory(true));
        concurrencyButton.setOnAction(e -> runConcurrencyTest());
        concurrencyButton.setTooltip(new Tooltip(
                "Fires two withdrawals of the entered amount at the same instant on two worker threads."));
        HBox actionRow = new HBox(10, refreshButton, historyButton, concurrencyButton);
        actionRow.setAlignment(Pos.CENTER_LEFT);

        progress.setVisible(false);
        progress.setPrefSize(22, 22);
        statusLabel.setWrapText(true);
        statusLabel.setMaxWidth(Double.MAX_VALUE);
        statusLabel.setMinHeight(Region.USE_PREF_SIZE);
        HBox.setHgrow(statusLabel, Priority.ALWAYS);
        HBox statusRow = new HBox(10, progress, statusLabel);
        statusRow.setAlignment(Pos.CENTER_LEFT);

        buildHistoryTable();
        Label historyTitle = new Label("Transaction history (newest first)");
        historyTitle.getStyleClass().add("section-title");
        VBox.setVgrow(historyTable, Priority.ALWAYS);

        VBox center = new VBox(14, balanceCard, amountRow, actionRow, statusRow, historyTitle, historyTable);
        center.setPadding(new Insets(20));

        BorderPane pane = new BorderPane();
        pane.setTop(header);
        pane.setCenter(center);
        return pane;
    }

    private void buildHistoryTable() {
        TableColumn<Transaction, Long> idCol = new TableColumn<>("Transaction ID");
        idCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().transactionId()));

        TableColumn<Transaction, LocalDateTime> timeCol = new TableColumn<>("Date / Time");
        timeCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().transactionTime()));
        timeCol.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(LocalDateTime t, boolean empty) {
                super.updateItem(t, empty);
                setText(empty || t == null ? null : TIME_FMT.format(t));
            }
        });

        TableColumn<Transaction, TransactionType> typeCol = new TableColumn<>("Type");
        typeCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().type()));

        TableColumn<Transaction, BigDecimal> amountCol = new TableColumn<>("Amount");
        amountCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().amount()));
        amountCol.setCellFactory(col -> moneyCell());

        TableColumn<Transaction, BigDecimal> balCol = new TableColumn<>("Balance After");
        balCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().balanceAfter()));
        balCol.setCellFactory(col -> moneyCell());

        historyTable.getColumns().add(idCol);
        historyTable.getColumns().add(timeCol);
        historyTable.getColumns().add(typeCol);
        historyTable.getColumns().add(amountCol);
        historyTable.getColumns().add(balCol);
        historyTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        historyTable.setPlaceholder(new Label("No transactions loaded."));
    }

    private static TableCell<Transaction, BigDecimal> moneyCell() {
        return new TableCell<>() {
            @Override
            protected void updateItem(BigDecimal v, boolean empty) {
                super.updateItem(v, empty);
                setText(empty || v == null ? null : CURRENCY.format(v));
                setAlignment(Pos.CENTER_RIGHT);
            }
        };
    }


    private void handleTransaction(TransactionType type) {
        BigDecimal amount;
        try {
            amount = InputValidator.parseAmount(amountField.getText());   // no DB work if invalid
        } catch (ValidationException ex) {
            setStatus("Failed: " + ex.getMessage(), Status.FAILED);
            return;
        }

        int accountId = account.accountId();
        beginWork("Processing " + type.toString().toLowerCase() + " of " + CURRENCY.format(amount) + "…");

        BackgroundTasks.run(
                () -> type == TransactionType.DEPOSIT
                        ? atmService.depositMoney(accountId, amount)
                        : atmService.withdrawMoney(accountId, amount),
                result -> {
                    endWork();
                    amountField.clear();
                    showBalance(result.newBalance());
                    setStatus("Successful: " + type + " of " + CURRENCY.format(result.amount())
                            + ". New balance " + CURRENCY.format(result.newBalance())
                            + " (transaction #" + result.transactionId() + ").", Status.SUCCESS);
                    loadHistory(false);   // keep the confirmation message visible
                },
                msg -> {
                    endWork();
                    setStatus("Failed: " + msg, Status.FAILED);
                });
    }

    /**
     * @param report true to show Processing/Successful in the status line; false for a silent refresh
     */
    private void refreshBalance(boolean report) {
        beginWork(report ? "Processing: retrieving balance…" : null);
        BackgroundTasks.run(
                () -> atmService.refreshAccount(account.accountId()),
                fresh -> {
                    endWork();
                    showBalance(fresh.balance());
                    if (report) {
                        setStatus("Successful: balance refreshed.", Status.SUCCESS);
                    }
                },
                msg -> {
                    endWork();
                    setStatus("Failed: " + msg, Status.FAILED);
                });
    }

    /**
     * @param report true to show Processing/Successful in the status line; false for a silent reload
     */
    private void loadHistory(boolean report) {
        beginWork(report ? "Processing: loading transaction history…" : null);
        BackgroundTasks.run(
                () -> atmService.getHistory(account.accountId()),
                rows -> {
                    endWork();
                    historyTable.setItems(FXCollections.observableArrayList(rows));
                    if (report) {
                        setStatus("Successful: " + rows.size() + " transaction(s) loaded.", Status.SUCCESS);
                    }
                },
                msg -> {
                    endWork();
                    setStatus("Failed: could not load history. " + msg, Status.FAILED);
                });
    }

    /**
     * Two worker threads wait on a latch, then call withdraw() at the same moment
     * for the same account. With SELECT ... FOR UPDATE, the second waits for the
     * first to commit and then sees the reduced balance, so at most the valid
     * withdrawal(s) succeed and the balance never goes negative.
     */
    private void runConcurrencyTest() {
        BigDecimal amount;
        try {
            amount = InputValidator.parseAmount(amountField.getText());
        } catch (ValidationException ex) {
            setStatus("Failed: enter the amount for each of the two withdrawals first. " + ex.getMessage(), Status.FAILED);
            return;
        }

        int accountId = account.accountId();
        CountDownLatch startGun = new CountDownLatch(1);
        List<String> outcomes = new ArrayList<>();
        int[] finished = {0};

        beginWork("Processing: two simultaneous withdrawals of " + CURRENCY.format(amount) + "…");

        for (int i = 1; i <= 2; i++) {
            String worker = "Worker " + i;
            BackgroundTasks.run(
                    () -> {
                        startGun.await(5, TimeUnit.SECONDS);   // both threads released together
                        return atmService.withdrawMoney(accountId, amount);
                    },
                    (TransactionResult r) -> {
                        outcomes.add(worker + ": SUCCESS, balance after " + CURRENCY.format(r.newBalance()));
                        onConcurrencyWorkerDone(outcomes, ++finished[0]);
                    },
                    msg -> {
                        outcomes.add(worker + ": REJECTED (" + msg + ")");
                        onConcurrencyWorkerDone(outcomes, ++finished[0]);
                    });
        }
        startGun.countDown();
    }

    private void onConcurrencyWorkerDone(List<String> outcomes, int finishedCount) {
        if (finishedCount < 2) {
            return;
        }
        endWork();
        setStatus("Concurrency test complete. " + String.join("  |  ", outcomes), Status.SUCCESS);
        refreshBalance(false);
        loadHistory(false);
    }

    private void logout() {
        account = null;
        historyTable.getItems().clear();
        MainApp.showLogin(stage);
    }


    //============= HELPER METHODS ===============
    private enum Status {PROCESSING, SUCCESS, FAILED}

    private void beginWork(String message) {
        busyCount++;
        updateBusyState();
        if (message != null) {
            setStatus(message, Status.PROCESSING);
        }
    }

    private void endWork() {
        busyCount = Math.max(0, busyCount - 1);
        updateBusyState();
    }

    /**
     * Disables action buttons when anything is running, this reduces duplicate submissions.
     */
    private void updateBusyState() {
        boolean busy = busyCount > 0;
        depositButton.setDisable(busy);
        withdrawButton.setDisable(busy);
        refreshButton.setDisable(busy);
        historyButton.setDisable(busy);
        concurrencyButton.setDisable(busy);
        progress.setVisible(busy);
    }

    private void showBalance(BigDecimal balance) {
        if (account != null) {
            account = account.withBalance(balance);
        }
        balanceLabel.setText(CURRENCY.format(balance));
    }

    private void setStatus(String text, Status status) {
        statusLabel.getStyleClass().removeAll("status-processing", "status-success", "status-failed");
        statusLabel.getStyleClass().add(switch (status) {
            case PROCESSING -> "status-processing";
            case SUCCESS -> "status-success";
            case FAILED -> "status-failed";
        });
        statusLabel.setText(text);
    }
}
