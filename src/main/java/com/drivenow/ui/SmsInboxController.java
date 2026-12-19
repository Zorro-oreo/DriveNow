package com.drivenow.ui;

import com.drivenow.AppContext;
import com.drivenow.model.Notification;
import com.drivenow.model.Reservation;
import com.drivenow.model.ReservationStatus;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** UC-06, UC-22: a stand-in for the customers' phones. */
public class SmsInboxController {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("dd MMM HH:mm");

    @FXML private ListView<Notification> messageList;
    @FXML private Label messageLabel;

    private final AppContext ctx = AppContext.get();

    @FXML
    private void initialize() {
        messageList.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(Notification n, boolean empty) {
                super.updateItem(n, empty);
                if (empty || n == null) {
                    setText(null);
                } else {
                    setText("To " + n.getCustomer().getName() + " (" + n.getCustomer().getPhone() + ")  ·  "
                            + n.getSentAt().format(STAMP) + "\n" + n.getMessage());
                    setWrapText(true);
                    setPrefWidth(0);
                }
            }
        });
        onRefresh();
    }

    @FXML
    private void onRefresh() {
        List<Notification> texts = new ArrayList<>(ctx.getSms().getOutbox());
        Collections.reverse(texts);                         // newest first
        messageList.getItems().setAll(texts);
    }

    @FXML private void onReply1() { reply(1); }
    @FXML private void onReply2() { reply(2); }
    @FXML private void onReply3() { reply(3); }

    /** UC-06: the customer's reply goes to ReservationService.respondToConflict. */
    private void reply(int option) {
        Notification n = messageList.getSelectionModel().getSelectedItem();
        Reservation r = n == null ? null : n.getReservation();
        if (r == null) {
            show("Select a maintenance text first.", true);
            return;
        }
        if (r.getStatus() != ReservationStatus.AWAITING_DECISION) {
            show(r.getNumber() + " is not waiting for a reply (status: " + r.getStatus() + ").", true);
            return;
        }
        try {
            ctx.getReservations().respondToConflict(r, option);
            show("Reply " + option + " sent for " + r.getNumber() + ". Status: " + r.getStatus()
                    + ", car: " + r.getCar().getModel() + " (" + r.getCar().getPlate() + ").", false);
            onRefresh();
        } catch (RuntimeException e) {
            show(e.getMessage(), true);
        }
    }

    private void show(String text, boolean error) {
        messageLabel.setText(text);
        messageLabel.getStyleClass().setAll(error ? "error-text" : "success-text");
    }
}
