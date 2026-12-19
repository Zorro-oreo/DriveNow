package com.drivenow.ui;

import com.drivenow.AppContext;
import com.drivenow.data.DataStore;
import com.drivenow.model.*;
import com.drivenow.model.pricing.PricingRule;
import com.drivenow.service.AdminService;
import javafx.beans.property.SimpleStringProperty;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.util.StringConverter;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** Admin screen: UC-16 to UC-20. Every button calls one AdminService method. */
public class AdminController {

    @FXML private Label welcomeLabel;
    @FXML private Label messageLabel;

    // cars
    @FXML private TableView<Car> carTable;
    @FXML private TableColumn<Car, String> carPlateCol, carModelCol, carYearCol, carCategoryCol,
            carBranchCol, carKmCol, carStatusCol;
    @FXML private TextField carPlateField, carModelField, carYearField, carKmField;
    @FXML private ComboBox<CarCategory> carCategoryBox;
    @FXML private ComboBox<Branch> carBranchBox;

    // branches
    @FXML private TableView<Branch> branchTable;
    @FXML private TableColumn<Branch, String> branchNameCol, branchCityCol, branchAddressCol, branchCarsCol;
    @FXML private TextField branchNameField, branchCityField, branchAddressField;

    // staff
    @FXML private TableView<Staff> staffTable;
    @FXML private TableColumn<Staff, String> staffNameCol, staffEmailCol, staffPhoneCol, staffIdCol,
            staffBranchCol, staffRoleCol;
    @FXML private TextField staffNameField, staffPhoneField, staffEmailField, staffIdField;
    @FXML private PasswordField staffPasswordField;
    @FXML private ComboBox<Branch> staffBranchBox;

    // pricing and service
    @FXML private TableView<CarCategory> categoryTable;
    @FXML private TableColumn<CarCategory, String> catNameCol, catRateCol, catKmCol, catDaysCol, catRankCol;
    @FXML private TextField catRateField, catKmField, catDaysField;
    @FXML private ListView<PricingRule> ruleList;
    @FXML private ComboBox<String> ruleTypeBox;
    @FXML private TextField ruleMultiplierField, ruleMinDaysField;
    @FXML private ComboBox<Branch> ruleBranchBox;
    @FXML private DatePicker ruleFromPicker, ruleToPicker;

    private final AppContext ctx = AppContext.get();
    private final DataStore store = ctx.getStore();
    private final AdminService admin = ctx.getAdmin();
    private Admin me;

    @FXML
    private void initialize() {
        me = (Admin) ctx.getAuth().getCurrentUser();
        welcomeLabel.setText("Hi, " + me.getName().split(" ")[0] + "  \u00b7  Admin");

        // cars
        carPlateCol.setCellValueFactory(c -> text(c.getValue().getPlate()));
        carModelCol.setCellValueFactory(c -> text(c.getValue().getModel()));
        carYearCol.setCellValueFactory(c -> text(String.valueOf(c.getValue().getYear())));
        carCategoryCol.setCellValueFactory(c -> text(c.getValue().getCategory().getName()));
        carBranchCol.setCellValueFactory(c -> text(c.getValue().getBranch().getName()));
        carKmCol.setCellValueFactory(c -> text(String.valueOf(c.getValue().getKm())));
        carStatusCol.setCellValueFactory(c -> text(c.getValue().getStatus().name()));
        showNames(carCategoryBox, CarCategory::getName);
        showNames(carBranchBox, Branch::getName);
        carTable.getSelectionModel().selectedItemProperty().addListener((o, old, c) -> {
            if (c == null) return;
            carPlateField.setText(c.getPlate());
            carModelField.setText(c.getModel());
            carYearField.setText(String.valueOf(c.getYear()));
            carKmField.setText(String.valueOf(c.getKm()));
            carCategoryBox.setValue(c.getCategory());
            carBranchBox.setValue(c.getBranch());
        });

        // branches
        branchNameCol.setCellValueFactory(c -> text(c.getValue().getName()));
        branchCityCol.setCellValueFactory(c -> text(c.getValue().getCity()));
        branchAddressCol.setCellValueFactory(c -> text(c.getValue().getAddress()));
        branchCarsCol.setCellValueFactory(c -> text(String.valueOf(c.getValue().getCars().size())));
        branchTable.getSelectionModel().selectedItemProperty().addListener((o, old, b) -> {
            if (b == null) return;
            branchNameField.setText(b.getName());
            branchCityField.setText(b.getCity());
            branchAddressField.setText(b.getAddress());
        });

        // staff
        staffNameCol.setCellValueFactory(c -> text(c.getValue().getName()));
        staffEmailCol.setCellValueFactory(c -> text(c.getValue().getEmail()));
        staffPhoneCol.setCellValueFactory(c -> text(c.getValue().getPhone()));
        staffIdCol.setCellValueFactory(c -> text(c.getValue().getEmployeeId()));
        staffBranchCol.setCellValueFactory(c -> text(c.getValue().getBranch() == null ? "-" : c.getValue().getBranch().getName()));
        staffRoleCol.setCellValueFactory(c -> text(c.getValue().getRole().name()));
        showNames(staffBranchBox, Branch::getName);
        staffTable.getSelectionModel().selectedItemProperty().addListener((o, old, s) -> {
            if (s == null) return;
            staffNameField.setText(s.getName());
            staffPhoneField.setText(s.getPhone());
            staffEmailField.setText(s.getEmail());
            staffIdField.setText(s.getEmployeeId());
            staffPasswordField.clear();
            staffBranchBox.setValue(s.getBranch());
        });

        // categories and rules
        catNameCol.setCellValueFactory(c -> text(c.getValue().getName()));
        catRateCol.setCellValueFactory(c -> text(String.format("%.0f", c.getValue().getBaseDailyRate())));
        catKmCol.setCellValueFactory(c -> text(String.valueOf(c.getValue().getIntervalKm())));
        catDaysCol.setCellValueFactory(c -> text(String.valueOf(c.getValue().getIntervalDays())));
        catRankCol.setCellValueFactory(c -> text(String.valueOf(c.getValue().getRank())));
        categoryTable.getSelectionModel().selectedItemProperty().addListener((o, old, c) -> {
            if (c == null) return;
            catRateField.setText(String.format("%.0f", c.getBaseDailyRate()));
            catKmField.setText(String.valueOf(c.getIntervalKm()));
            catDaysField.setText(String.valueOf(c.getIntervalDays()));
        });
        ruleList.setCellFactory(list -> new ListCell<>() {
            @Override protected void updateItem(PricingRule r, boolean empty) {
                super.updateItem(r, empty);
                setText(empty || r == null ? null : r.describe());
            }
        });
        ruleTypeBox.getItems().setAll("Branch", "Season", "Duration");
        showNames(ruleBranchBox, Branch::getName);

        refreshAll();
    }

    // ---------- cars (UC-18) ----------

    @FXML
    private void onAddCar() {
        run(() -> admin.addCar(me, carPlateField.getText(), carModelField.getText(),
                number(carYearField, "Year"), number(carKmField, "Km"),
                carCategoryBox.getValue(), carBranchBox.getValue()), "Car added.");
    }

    @FXML
    private void onSaveCar() {
        Car car = carTable.getSelectionModel().getSelectedItem();
        if (car == null) { show("Select a car in the table first.", true); return; }
        // plate is the car's id, and mileage only changes through pickups and returns
        if (!car.getPlate().equalsIgnoreCase(carPlateField.getText().trim())) {
            show("The plate can't be changed. Remove the car and add it again instead.", true);
            return;
        }
        if (!String.valueOf(car.getKm()).equals(carKmField.getText().trim())) {
            show("Mileage is updated by recording pickups and returns, not here.", true);
            return;
        }
        run(() -> admin.updateCar(me, car, carModelField.getText(), number(carYearField, "Year"),
                carCategoryBox.getValue(), carBranchBox.getValue()), "Car " + car.getPlate() + " saved.");
    }

    @FXML
    private void onRemoveCar() {
        Car car = carTable.getSelectionModel().getSelectedItem();
        if (car != null && confirm("Remove car " + car.getPlate() + "?")) {
            run(() -> admin.removeCar(me, car), "Car removed.");
        }
    }

    // ---------- branches (UC-19) ----------

    @FXML
    private void onAddBranch() {
        run(() -> admin.addBranch(me, branchNameField.getText(), branchCityField.getText(),
                branchAddressField.getText()), "Branch added.");
    }

    @FXML
    private void onSaveBranch() {
        Branch b = branchTable.getSelectionModel().getSelectedItem();
        run(() -> admin.updateBranch(me, b, branchNameField.getText(), branchCityField.getText(),
                branchAddressField.getText()), "Branch saved.");
    }

    @FXML
    private void onRemoveBranch() {
        Branch b = branchTable.getSelectionModel().getSelectedItem();
        if (b != null && confirm("Remove branch " + b.getName() + "?")) {
            run(() -> admin.removeBranch(me, b), "Branch removed.");
        }
    }

    // ---------- staff (UC-20) ----------

    @FXML
    private void onAddStaff() {
        run(() -> admin.addStaff(me, staffNameField.getText(), staffPhoneField.getText(),
                staffEmailField.getText(), staffPasswordField.getText(), staffIdField.getText(),
                staffBranchBox.getValue()), "Staff account added.");
    }

    @FXML
    private void onSaveStaff() {
        Staff s = staffTable.getSelectionModel().getSelectedItem();
        run(() -> admin.updateStaff(me, s, staffNameField.getText(), staffPhoneField.getText(),
                staffEmailField.getText(), staffBranchBox.getValue()), "Staff account saved.");
    }

    @FXML
    private void onRemoveStaff() {
        Staff s = staffTable.getSelectionModel().getSelectedItem();
        if (s != null && confirm("Remove " + s.getName() + "'s account?")) {
            run(() -> admin.removeStaff(me, s), "Staff account removed.");
        }
    }

    // ---------- categories and pricing rules (UC-16, UC-17) ----------

    @FXML
    private void onSaveCategory() {
        CarCategory c = categoryTable.getSelectionModel().getSelectedItem();
        run(() -> admin.updateCategory(me, c, decimal(catRateField, "Daily rate"),
                number(catKmField, "Km"), number(catDaysField, "Days")), "Category saved.");
    }

    @FXML
    private void onAddRule() {
        String type = ruleTypeBox.getValue();
        if (type == null) { show("Choose a rule type first.", true); return; }
        run(() -> {
            double m = decimal(ruleMultiplierField, "Multiplier");
            switch (type) {
                case "Branch" -> admin.addBranchRule(me, ruleBranchBox.getValue(), m);
                case "Season" -> admin.addSeasonRule(me, ruleFromPicker.getValue(), ruleToPicker.getValue(), m);
                default -> admin.addDurationRule(me, number(ruleMinDaysField, "Min days"), m);
            }
        }, type + " rule added.");
    }

    @FXML
    private void onRemoveRule() {
        PricingRule r = ruleList.getSelectionModel().getSelectedItem();
        if (r != null && confirm("Remove \"" + r.describe() + "\"?")) {
            run(() -> admin.removeRule(me, r), "Rule removed.");
        }
    }

    // ---------- top bar ----------

    @FXML
    private void onTabChanged() {
        if (carTable != null) refreshAll();
    }

    @FXML
    private void onStaffView() {
        SceneManager.show("staff-view.fxml");
    }

    @FXML
    private void onLogout() {
        ctx.getAuth().logout();
        SceneManager.show("login-view.fxml");
    }

    // ---------- helpers ----------

    /** Run one admin action, show its result, and reload every table. */
    private void run(Runnable action, String success) {
        try {
            action.run();
            show(success, false);
            refreshAll();
        } catch (RuntimeException e) {
            show(e.getMessage(), true);
        }
    }

    private void refreshAll() {
        List<Staff> staff = new ArrayList<>();
        for (User u : store.getUsers()) {
            if (u instanceof Staff s) staff.add(s);
        }
        carTable.getItems().setAll(store.getCars());
        branchTable.getItems().setAll(store.getBranches());
        staffTable.getItems().setAll(staff);
        categoryTable.getItems().setAll(store.getCategories());
        ruleList.getItems().setAll(store.getPricingRules());
        carCategoryBox.getItems().setAll(store.getCategories());
        carBranchBox.getItems().setAll(store.getBranches());
        staffBranchBox.getItems().setAll(store.getBranches());
        ruleBranchBox.getItems().setAll(store.getBranches());
        carTable.refresh();
        branchTable.refresh();
        staffTable.refresh();
        categoryTable.refresh();
    }

    private boolean confirm(String question) {
        return new Alert(Alert.AlertType.CONFIRMATION, question).showAndWait()
                .orElse(ButtonType.CANCEL) == ButtonType.OK;
    }

    private static int number(TextField field, String name) {
        try {
            return Integer.parseInt(field.getText().trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(name + " must be a whole number.");
        }
    }

    private static double decimal(TextField field, String name) {
        try {
            return Double.parseDouble(field.getText().trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(name + " must be a number, e.g. 1.15.");
        }
    }

    private void show(String text, boolean error) {
        messageLabel.setText(text);
        messageLabel.getStyleClass().setAll(error ? "error-text" : "success-text");
    }

    private static SimpleStringProperty text(String s) {
        return new SimpleStringProperty(s);
    }

    private static <T> void showNames(ComboBox<T> box, Function<T, String> name) {
        box.setConverter(new StringConverter<>() {
            @Override public String toString(T item) { return item == null ? "" : name.apply(item); }
            @Override public T fromString(String s) { return null; }
        });
    }
}
