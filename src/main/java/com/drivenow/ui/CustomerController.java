package com.drivenow.ui;

import com.drivenow.AppContext;
import com.drivenow.data.DataStore;
import com.drivenow.model.*;
import com.drivenow.service.PaymentDeclinedException;
import com.drivenow.service.ReservationService;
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