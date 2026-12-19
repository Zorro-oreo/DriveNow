package com.drivenow.ui;

import com.drivenow.AppContext;
import com.drivenow.data.DataStore;
import com.drivenow.model.*;
import com.drivenow.service.PaymentDeclinedException;
import com.drivenow.service.ReservationService;
import com.drivenow.util.Validator;
import javafx.beans.property.SimpleStringProperty;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.util.List;
import java.util.function.Function;

public class CustomerController {

    @FXML private Label welcomeLabel;
    @FXML private ComboBox<Branch> branchBox;
    @FXML private ComboBox<CarCategory> categoryBox;
    @FXML private DatePicker fromPicker;
    @FXML private DatePicker toPicker;
    @FXML private TableView<Car> carTable;
    @FXML private TableColumn<Car, String> plateCol;
    @FXML private TableColumn<Car, String> modelCol;
    @FXML private TableColumn<Car, String> categoryCol;
    @FXML private TableColumn<Car, String> yearCol;
    @FXML private TableColumn<Car, String> priceCol;
    @FXML private ComboBox<Branch> returnBranchBox;
    @FXML private TextField cardField;
    @FXML private TextArea breakdownArea;
    @FXML private Label messageLabel;

    @FXML private TableView<Reservation> resTable;
    @FXML private TableColumn<Reservation, String> resNumberCol;
    @FXML private TableColumn<Reservation, String> resCarCol;
    @FXML private TableColumn<Reservation, String> resRouteCol;
    @FXML private TableColumn<Reservation, String> resDatesCol;
    @FXML private TableColumn<Reservation, String> resStatusCol;
    @FXML private TableColumn<Reservation, String> resTotalCol;
    @FXML private DatePicker modFromPicker;
    @FXML private DatePicker modToPicker;
    @FXML private ComboBox<Branch> modReturnBox;
    @FXML private TextField modCardField;
    @FXML private Label resMessageLabel;

    @FXML private TextField nameField;
    @FXML private TextField phoneField;
    @FXML private TextField emailField;
    @FXML private TextField licenseField;
    @FXML private Label profileMessageLabel;

    private final AppContext ctx = AppContext.get();
    private final ReservationService reservations = ctx.getReservations();
    private Customer me;

    // what the last search used, so prices and the booking match the table
    private Branch searchedBranch;
    private LocalDate searchedFrom;
    private LocalDate searchedTo;
    private int failedAttempts = 0;

    @FXML
    private void initialize() {
        me = (Customer) ctx.getAuth().getCurrentUser();
        welcomeLabel.setText("Hi, " + me.getName().split(" ")[0] + "  ·  Customer");

        DataStore store = ctx.getStore();
        branchBox.getItems().setAll(store.getBranches());
        returnBranchBox.getItems().setAll(store.getBranches());
        categoryBox.getItems().add(null);                 // null = all categories
        categoryBox.getItems().addAll(store.getCategories());
        showNames(branchBox, Branch::getName, "");
        showNames(returnBranchBox, Branch::getName, "");
        showNames(categoryBox, CarCategory::getName, "All categories");
        branchBox.getSelectionModel().selectFirst();
        categoryBox.getSelectionModel().selectFirst();
        fromPicker.setValue(LocalDate.now().plusDays(1));
        toPicker.setValue(LocalDate.now().plusDays(4));

        plateCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPlate()));
        modelCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getModel()));
        categoryCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCategory().getName()));
        yearCol.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getYear())));
        priceCol.setCellValueFactory(c -> new SimpleStringProperty(priceFor(c.getValue())));

        // ----- My reservations tab -----
        resNumberCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getNumber()));
        resCarCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getCar().getModel() + " (" + c.getValue().getCar().getPlate() + ")"));
        resRouteCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getPickupBranch().getName() + " → " + c.getValue().getReturnBranch().getName()));
        resDatesCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getPickupDate() + " → " + c.getValue().getReturnDate()));
        resStatusCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getStatus().name()));
        resTotalCol.setCellValueFactory(c -> new SimpleStringProperty(
                String.format("%.0f", c.getValue().getTotalPrice())));

        modReturnBox.getItems().setAll(store.getBranches());
        showNames(modReturnBox, Branch::getName, "");

        // fill the modify form with the selected booking's current values
        resTable.getSelectionModel().selectedItemProperty().addListener((obs, old, r) -> {
            if (r != null) {
                modFromPicker.setValue(r.getPickupDate());
                modToPicker.setValue(r.getReturnDate());
                modReturnBox.setValue(r.getReturnBranch());
            }
        });

        // ----- Profile tab -----
        nameField.setText(me.getName());
        phoneField.setText(me.getPhone());
        emailField.setText(me.getEmail());
        licenseField.setText(me.getLicenseNumber());
    }

    /** UC-03, FR-04/05: available cars at a branch for a date range. */
    @FXML
    private void onSearch() {
        try {
            List<Car> cars = reservations.searchCars(branchBox.getValue(), categoryBox.getValue(),
                    fromPicker.getValue(), toPicker.getValue());
            searchedBranch = branchBox.getValue();
            searchedFrom = fromPicker.getValue();
            searchedTo = toPicker.getValue();
            carTable.getItems().setAll(cars);
            returnBranchBox.setValue(searchedBranch);
            breakdownArea.clear();
            showMessage(cars.size() + " car(s) available.", false);
        } catch (RuntimeException e) {
            showMessage(e.getMessage(), true);
        }
    }

    /** FR-19: price breakdown before confirming. */
    @FXML
    private void onShowPrice() {
        Car car = selectedCar();
        if (car == null) return;
        try {
            breakdownArea.setText(reservations.quote(car, searchedBranch, returnBranchBox.getValue(),
                    searchedFrom, searchedTo).toString());
        } catch (RuntimeException e) {
            showMessage(e.getMessage(), true);
        }
    }

    /** UC-04: reserve and pay; up to 3 payment attempts. */
    @FXML
    private void onConfirm() {
        Car car = selectedCar();
        if (car == null) return;
        if (!Validator.isValidCard(cardField.getText())) {
            showMessage("Enter a valid card number (13 to 19 digits).", true);
            return;
        }
        try {
            Reservation r = reservations.makeReservation(me, car, searchedBranch, returnBranchBox.getValue(),
                    searchedFrom, searchedTo, cardField.getText());
            failedAttempts = 0;
            cardField.clear();
            new Alert(Alert.AlertType.INFORMATION,
                    "Reservation " + r.getNumber() + " is confirmed.\nTotal paid: "
                            + String.format("%.2f EGP", r.getTotalPrice())).showAndWait();
            onSearch();
        } catch (PaymentDeclinedException e) {
            failedAttempts++;
            if (failedAttempts >= 3) {
                failedAttempts = 0;
                breakdownArea.clear();
                showMessage("Payment declined 3 times. No reservation was made.", true);
            } else {
                showMessage(e.getMessage() + " (" + (3 - failedAttempts) + " attempt(s) left)", true);
            }
        } catch (RuntimeException e) {
            showMessage(e.getMessage(), true);
        }
    }

    /** Reload the table whenever the tab is opened. */
    @FXML
    private void onReservationsTab() {
        if (resTable != null) {
            resTable.getItems().setAll(me.getReservations());
            resTable.refresh();
        }
    }

    /** UC-05, FR-08: cancel before pickup; the payment is refunded (FR-28). */
    @FXML
    private void onCancelBooking() {
        Reservation r = resTable.getSelectionModel().getSelectedItem();
        if (r == null) { showResMessage("Select a booking first.", true); return; }
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Cancel " + r.getNumber() + "? The full amount will be refunded.");
        if (confirm.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;
        try {
            reservations.cancel(r);
            showResMessage(r.getNumber() + " cancelled and refunded.", false);
            onReservationsTab();
        } catch (RuntimeException e) {
            showResMessage(e.getMessage(), true);
        }
    }

    /** UC-05, FR-08: change dates or return branch; the price difference is charged or refunded. */
    @FXML
    private void onModify() {
        Reservation r = resTable.getSelectionModel().getSelectedItem();
        if (r == null) { showResMessage("Select a booking first.", true); return; }
        if (!modCardField.getText().isBlank() && !Validator.isValidCard(modCardField.getText())) {
            showResMessage("Enter a valid card number (13 to 19 digits).", true);
            return;
        }
        try {
            reservations.modify(r, modFromPicker.getValue(), modToPicker.getValue(),
                    modReturnBox.getValue(), modCardField.getText());
            modCardField.clear();
            showResMessage(r.getNumber() + " updated. New total: "
                    + String.format("%.2f EGP", r.getTotalPrice()), false);
            onReservationsTab();
        } catch (RuntimeException e) {
            showResMessage(e.getMessage(), true);
        }
    }

    /** UC-02, FR-03: update name, phone, email. */
    @FXML
    private void onSaveProfile() {
        try {
            me.updateProfile(nameField.getText(), phoneField.getText(), emailField.getText());
            ctx.getStore().save();
            welcomeLabel.setText("Hi, " + me.getName().split(" ")[0] + "  ·  Customer");
            profileMessageLabel.setText("Saved.");
            profileMessageLabel.getStyleClass().setAll("success-text");
        } catch (RuntimeException e) {
            profileMessageLabel.setText(e.getMessage());
            profileMessageLabel.getStyleClass().setAll("error-text");
        }
    }

    @FXML
    private void onLogout() {
        ctx.getAuth().logout();
        SceneManager.show("login-view.fxml");
    }

    // ---------- helpers ----------

    private Car selectedCar() {
        Car car = carTable.getSelectionModel().getSelectedItem();
        if (car == null) {
            showMessage("Select a car in the table first.", true);
        }
        return car;
    }

    private String priceFor(Car car) {
        try {
            return String.format("%.0f", reservations.quote(car, searchedBranch, searchedBranch,
                    searchedFrom, searchedTo).getTotal());
        } catch (RuntimeException e) {
            return "-";
        }
    }

    private void showResMessage(String text, boolean error) {
        resMessageLabel.setText(text);
        resMessageLabel.getStyleClass().setAll(error ? "error-text" : "success-text");
    }

    private void showMessage(String text, boolean error) {
        messageLabel.setText(text);
        messageLabel.getStyleClass().setAll(error ? "error-text" : "success-text");
    }

    private static <T> void showNames(ComboBox<T> box, Function<T, String> name, String nullText) {
        box.setConverter(new StringConverter<>() {
            @Override public String toString(T item) { return item == null ? nullText : name.apply(item); }
            @Override public T fromString(String s) { return null; }
        });
    }
}