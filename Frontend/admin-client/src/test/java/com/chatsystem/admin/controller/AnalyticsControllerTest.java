package com.chatsystem.admin.controller;

import com.chatsystem.admin.JavaFxTestSupport;
import com.chatsystem.admin.TestContexts;
import com.chatsystem.shared.service.AdminService;
import javafx.scene.control.Button;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;
import java.lang.reflect.Proxy;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AnalyticsControllerTest extends JavaFxTestSupport {
    @Test void refreshReusesTheCurrentFiltersAndIsDisabledWhileLoading() throws Exception {
        onFx(() -> {
            var calls = new ArrayList<AdminService.StatsFilter>();
            var delegate = TestContexts.create().admin();
            var service = (AdminService) Proxy.newProxyInstance(getClass().getClassLoader(),
                    new Class<?>[]{AdminService.class}, (proxy, method, args) -> {
                        if (method.getName().equals("findRegistrations")) {
                            calls.add((AdminService.StatsFilter) args[0]);
                        }
                        return method.invoke(delegate, args);
                    });
            var controller = new AnalyticsController(service);
            var registrations = AnalyticsController.class.getDeclaredMethod("registrations");
            registrations.setAccessible(true);
            var panel = (VBox) registrations.invoke(controller);
            var filters = (FlowPane) panel.getChildren().get(1);
            var from = (DatePicker) filters.getChildren().get(0);
            var to = (DatePicker) filters.getChildren().get(1);
            var name = (TextField) filters.getChildren().get(2);
            var sort = (ChoiceBox<?>) filters.getChildren().get(3);
            var refresh = (Button) filters.getChildren().get(4);
            var feedback = (Label) ((VBox) panel.getChildren().get(2)).getChildren().get(0);

            from.setValue(LocalDate.of(2026, 12, 4));
            to.setValue(LocalDate.of(2026, 12, 5));
            name.setText("Alex");
            sort.getSelectionModel().select(0);

            var selected = calls.get(calls.size() - 1);
            int callCount = calls.size();
            assertEquals(Instant.parse("2026-12-04T00:00:00Z"), selected.from());
            assertEquals(Instant.parse("2026-12-06T00:00:00Z"), selected.until());
            assertEquals("Alex", selected.query());
            assertEquals("NAME", selected.sort());

            feedback.setDisable(true);
            assertTrue(refresh.isDisabled());
            refresh.fire();
            assertEquals(callCount, calls.size());
            feedback.setDisable(false);
            assertFalse(refresh.isDisabled());
            refresh.fire();
            assertEquals(callCount + 1, calls.size());
            assertEquals(selected, calls.get(calls.size() - 1));
            return null;
        });
    }
}
