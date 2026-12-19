package com.drivenow.ui;

import com.drivenow.AppContext;
import com.drivenow.data.AuditEntry;
import com.drivenow.data.AuditLog;
import com.drivenow.data.DataStore;
import com.drivenow.model.*;
import com.drivenow.service.RentalService;
import javafx.beans.property.SimpleStringProperty;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class StaffController {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    @FXML private Label welcomeLabel;
    @FXML private Button adminButton;

    // reservations tab
    @FXML private TextField searchField;
    @FXML private TableView<Reservation> resTable;
    @FXML private TableColumn<Reservation, String> resNumberCol;
    @FXML private TableColumn<Reservation, String> resCustomerCol;
    @FXML private TableColumn<Reservation, String> resCarCol;
    @FXML private TableColumn<Reservation, String> resRouteCol;
    @FXML private TableColumn<Reservation, String> resDatesCol;
    @FXML private TableColumn<Reservation, String> resStatusCol;
    @FXML private TextField pickupKmField;
    @FXML private CheckBox licenseCheck;
    @FXML private TextField returnKmField;
    @FXML private DatePicker returnDatePicker;
    @FXML private TextField returnTimeField;
    @FXML private ComboBox<Branch> returnBranchBox;
    @FXML private TextField lateCardField;
    @FXML private Label resMessageLabel;

    // cars tab
    @FXML private CheckBox dueOnlyCheck;
    @FXML private TableView<Car> carTable;
    @FXML private TableColumn<Car, String> carPlateCol;
    @FXML private TableColumn<Car, String> carModelCol;
    @FXML private TableColumn<Car, String> carCategoryCol;
    @FXML private TableColumn<Car, String> carBranchCol;
    @FXML private TableColumn<Car, String> carKmCol;
    @FXML private TableColumn<Car, String> carSinceCol;
    @FXML private TableColumn<Car, String> carStatusCol;
    @FXML private TextField serviceNotesField;
    @FXML private Label carMessageLabel;

    // audit tab
    @FXML private TableView<AuditEntry> auditTable;
    @FXML private TableColumn<AuditEntry, String> auditTimeCol;
    @FXML private TableColumn<AuditEntry, String> auditUserCol;
    @FXML private TableColumn<AuditEntry, String> auditActionCol;

    private final AppContext ctx = AppContext.get();
    private final DataStore store = ctx.getStore();
    private final RentalService rentals = ctx.getRentals();
    private Staff me;

    @FXML
    private void initialize() {
        me = (Staff) ctx.getAuth().getCurrentUser();
        String role = me.getRole() == Role.ADMIN ? "Admin" : "Staff";
        String branch = me.getBranch() == null ? "" : " (" + me.getBranch().getName() + ")";
        welcomeLabel.setText("Hi, " + me.getName().split(" ")[0] + "  ·  " + role + branch);
        adminButton.setVisible(me.getRole() == Role.ADMIN);   // admins can switch back to their tools
        adminButton.setManaged(me.getRole() == Role.ADMIN);

        // reservations
        resNumberCol.setCellValueFactory(c -> text(c.getValue().getNumber()));
        resCustomerCol.setCellValueFactory(c -> text(c.getValue().getCustomer().getName()));
        resCarCol.setCellValueFactory(c -> text(c.getValue().getCar().getModel() + " (" + c.getValue().getCar().getPlate() + ")"));
        resRouteCol.setCellValueFactory(c -> text(c.getValue().getPickupBranch().getName() + " → " + c.getValue().getReturnBranch().getName()));
        resDatesCol.setCellValueFactory(c -> text(c.getValue().getPickupDate() + " → " + c.getValue().getReturnDate()));
        resStatusCol.setCellValueFactory(c -> text(c.getValue().getStatus().name()));

        returnBranchBox.getItems().setAll(store.getBranches());
        returnBranchBox.setConverter(new StringConverter<>() {
            @Override public String toString(Branch b) { return b == null ? "" : b.getName(); }
            @Override public Branch fromString(String s) { return null; }
        });
        returnBranchBox.setValue(me.getBranch());
        returnDatePicker.setValue(LocalDate.now());
        returnTimeField.setText(LocalTime.now().format(TIME));

        // when a booking is selected, suggest its expected return branch and the car's current km
        resTable.getSelectionModel().selectedItemProperty().addListener((obs, old, r) -> {
            if (r != null) {
                pickupKmField.setText(String.valueOf(r.getCar().getKm()));
                returnKmField.clear();
                returnBranchBox.setValue(r.getReturnBranch());
            }
        });

        // cars
        carPlateCol.setCellValueFactory(c -> text(c.getValue().getPlate()));
        carModelCol.setCellValueFactory(c -> text(c.getValue().getModel()));
        carCategoryCol.setCellValueFactory(c -> text(c.getValue().getCategory().getName()));
        carBranchCol.setCellValueFactory(c -> text(c.getValue().getBranch().getName()));
        carKmCol.setCellValueFactory(c -> text(String.valueOf(c.getValue().getKm())));
        carSinceCol.setCellValueFactory(c -> text(sinceService(c.getValue())));
        carStatusCol.setCellValueFactory(c -> text(c.getValue().getStatus().name()));

        // audit
        auditTimeCol.setCellValueFactory(c -> text(c.getValue().time().format(STAMP)));
        auditUserCol.setCellValueFactory(c -> text(c.getValue().userName()));
        auditActionCol.setCellValueFactory(c -> text(c.getValue().action()));

        onFilter();
    }

    // ---------- reservations (UC-10, UC-11, UC-14) ----------

    @FXML
    private void onReservationsTab() {
        if (resTable != null) onFilter();
    }

    /** UC-14, FR-15: records from all branches, filtered by number or customer name. */
    @FXML
    private void onFilter() {
        String q = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase();
        List<Reservation> result = new ArrayList<>();
        for (Reservation r : store.getReservations()) {
            if (q.isEmpty() || r.getNumber().toLowerCase().contains(q)
                    || r.getCustomer().getName().toLowerCase().contains(q)) {
                result.add(r);
            }
        }
        resTable.getItems().setAll(result);
        resTable.refresh();
    }

    /** UC-10, FR-09 */
    @FXML
    private void onPickup() {
        Reservation r = selectedReservation();
        if (r == null) return;
        try {
            rentals.recordPickup(me, r, parseKm(pickupKmField), licenseCheck.isSelected());
            licenseCheck.setSelected(false);
            showRes(r.getNumber() + " picked up: " + r.getCar().getModel() + " (" + r.getCar().getPlate() + ").", false);
            onFilter();
        } catch (RuntimeException e) {
            showRes(e.getMessage(), true);
        }
    }

    /** UC-10, FR-26: the customer refuses the replacement car at the counter. */
    @FXML
    private void onRefuse() {
        Reservation r = selectedReservation();
        if (r == null) return;
        try {
            rentals.refuseReplacement(me, r);
            showRes(r.getNumber() + " cancelled with a full refund.", false);
            onFilter();
        } catch (RuntimeException e) {
            showRes(e.getMessage(), true);
        }
    }

    /** UC-11, FR-10 to FR-14: late fee, one-way transfer, mileage, service check. */
    @FXML
    private void onReturn() {
        Reservation r = selectedReservation();
        if (r == null) return;
        try {
            LocalTime time = LocalTime.parse(returnTimeField.getText().trim(), TIME);
            LocalDateTime returnTime = LocalDateTime.of(returnDatePicker.getValue(), time);
            Car car = r.getCar();
            rentals.recordReturn(me, r, parseKm(returnKmField), returnTime,
                    returnBranchBox.getValue(), lateCardField.getText());
            lateCardField.clear();
            String msg = r.getNumber() + " returned to " + returnBranchBox.getValue().getName() + ".";
            if (r.getLateFee() > 0) msg += " Late fee: " + String.format("%.2f EGP", r.getLateFee()) + ".";
            if (car.getStatus() == CarStatus.DUE_FOR_SERVICE) msg += " Car is now due for service.";
            showRes(msg, false);
            onFilter();
        } catch (java.time.format.DateTimeParseException e) {
            showRes("Enter the return time as HH:mm, e.g. 19:30.", true);
        } catch (RuntimeException e) {
            showRes(e.getMessage(), true);
        }
    }

    // ---------- cars and service (UC-15, UC-21, UC-23) ----------

    @FXML
    private void onCarsTab() {
        if (carTable == null) return;
        List<Car> cars = new ArrayList<>();
        for (Car c : store.getCars()) {
            boolean needsService = c.getStatus() == CarStatus.DUE_FOR_SERVICE || c.getStatus() == CarStatus.IN_SERVICE;
            if (!dueOnlyCheck.isSelected() || needsService) cars.add(c);
        }
        carTable.getItems().setAll(cars);
        carTable.refresh();
    }

    /** UC-23 includes UC-21: run the daily check on demand. */
    @FXML
    private void onRunCheck() {
        try {
            ctx.getScheduler().checkServiceStatus();
            onCarsTab();
            long due = store.getCars().stream().filter(c -> c.getStatus() == CarStatus.DUE_FOR_SERVICE).count();
            showCar("Service check finished: " + due + " car(s) due for service.", false);
        } catch (RuntimeException e) {
            showCar(e.getMessage(), true);
        }
    }

    @FXML
    private void onStartService() {
        Car car = selectedCar();
        if (car == null) return;
        try {
            rentals.startService(me, car);
            showCar(car.getPlate() + " is now in service.", false);
            onCarsTab();
        } catch (RuntimeException e) {
            showCar(e.getMessage(), true);
        }
    }

    /** UC-15, FR-23: resets the counters and makes the car available again. */
    @FXML
    private void onRecordService() {
        Car car = selectedCar();
        if (car == null) return;
        try {
            rentals.recordService(me, car, serviceNotesField.getText());
            serviceNotesField.clear();
            showCar(car.getPlate() + " serviced and available again.", false);
            onCarsTab();
        } catch (RuntimeException e) {
            showCar(e.getMessage(), true);
        }
    }

    // ---------- audit log (NFR-09) ----------

    @FXML
    private void onAuditTab() {
        if (auditTable == null) return;
        List<AuditEntry> entries = new ArrayList<>(AuditLog.getInstance().getEntries());
        java.util.Collections.reverse(entries);           // newest first
        auditTable.getItems().setAll(entries);
    }

    // ---------- top bar ----------

    @FXML
    private void onAdminView() {
        SceneManager.show("admin-view.fxml");
    }

    @FXML
    private void onOpenSms() {
        SceneManager.openWindow("sms-inbox-view.fxml", "Customer phone (SMS)");
    }

    @FXML
    private void onLogout() {
        ctx.getAuth().logout();
        SceneManager.show("login-view.fxml");
    }

    // ---------- helpers ----------

    private Reservation selectedReservation() {
        Reservation r = resTable.getSelectionModel().getSelectedItem();
        if (r == null) showRes("Select a reservation first.", true);
        return r;
    }

    private Car selectedCar() {
        Car c = carTable.getSelectionModel().getSelectedItem();
        if (c == null) showCar("Select a car first.", true);
        return c;
    }

    private static int parseKm(TextField field) {
        try {
            return Integer.parseInt(field.getText().trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Enter the odometer reading as a whole number of km.");
        }
    }

    private static String sinceService(Car c) {
        int km = c.getKm() - c.getKmAtLastService();
        String days = c.getLastServiceDate() == null ? "-"
                : String.valueOf(java.time.temporal.ChronoUnit.DAYS.between(c.getLastServiceDate(), LocalDate.now()));
        return km + " km / " + days + " days";
    }

    private static SimpleStringProperty text(String s) {
        return new SimpleStringProperty(s);
    }

    private void showRes(String text, boolean error) {
        resMessageLabel.setText(text);
        resMessageLabel.getStyleClass().setAll(error ? "error-text" : "success-text");
    }

    private void showCar(String text, boolean error) {
        carMessageLabel.setText(text);
        carMessageLabel.getStyleClass().setAll(error ? "error-text" : "success-text");
    }
}
