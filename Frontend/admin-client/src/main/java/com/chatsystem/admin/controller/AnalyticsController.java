package com.chatsystem.admin.controller;

import com.chatsystem.shared.ui.DisplayDates;

import com.chatsystem.shared.model.*;
import com.chatsystem.shared.model.status.ActivityType;
import com.chatsystem.shared.service.AdminService;
import com.chatsystem.shared.service.AdminService.*;
import com.chatsystem.shared.ui.ServiceTasks;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.time.*;
import java.util.*;
import java.util.function.Function;
import java.util.stream.*;

/** Administrator statistics loaded from the service for each selected filter. */
public final class AnalyticsController {
    private final AdminService service;
    @FXML private TabPane analyticsTabs;
    public AnalyticsController(AdminService service) { this.service = Objects.requireNonNull(service); }

    @FXML private void initialize() {
        analyticsTabs.getTabs().setAll(
                tab("New registrations", registrations()),
                tab("Friend counts", friends()),
                tab("User activity", activity()),
                tab("Annual charts", charts()),
                tab("System logins", logins()));
    }
    private static Tab tab(String label, Node node) { Tab tab = new Tab(label, node); tab.setClosable(false); return tab; }
    private static VBox panel(String subtitle, Node filters, Node content) {
        VBox box = new VBox(14, new Label(subtitle), filters, content);
        box.getStyleClass().add("card");
        VBox.setVgrow(content, Priority.ALWAYS);
        return box;
    }
    private static TextField search(String prompt) { TextField t = new TextField(); t.setPromptText(prompt); t.setPrefWidth(220); return t; }
    private static ChoiceBox<String> order() {
        ChoiceBox<String> c = new ChoiceBox<>(FXCollections.observableArrayList("Name A-Z", "Newest first", "Oldest first"));
        c.setValue("Newest first"); return c;
    }
    private static ChoiceBox<String> compare() {
        ChoiceBox<String> c = new ChoiceBox<>(FXCollections.observableArrayList("Any", "=", "<", ">"));
        c.setValue("Any"); return c;
    }

    private static <T> TableColumn<T,String> column(String title, double width, Function<T,String> value) {
        TableColumn<T,String> result = new TableColumn<>(title);
        result.setPrefWidth(width);
        result.setCellValueFactory(c -> new ReadOnlyStringWrapper(value.apply(c.getValue())));
        return result;
    }
    private static <T> TableColumn<T,Instant> utcColumn(String title, double width, Function<T,Instant> value) {
        TableColumn<T,Instant> column = new TableColumn<>(title);
        column.setPrefWidth(width);
        column.setCellValueFactory(cell -> new javafx.beans.property.ReadOnlyObjectWrapper<>(value.apply(cell.getValue())));
        column.setCellFactory(view -> new TableCell<>() {
            @Override protected void updateItem(Instant item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : DisplayDates.utc(item));
            }
        });
        return column;
    }
    @SafeVarargs
    private static <T> TableView<T> table(double height, TableColumn<T,?>... cols) {
        TableView<T> t = new TableView<>(); t.setPrefHeight(height); t.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        t.getColumns().addAll(cols); return t;
    }
    private StatsFilter filter(TextField name, ChoiceBox<String> order, DatePicker from, DatePicker to,
                               String metric, ChoiceBox<String> comparison, TextField threshold) {
        String sort = switch (order.getValue()) { case "Name A-Z" -> "NAME"; case "Oldest first" -> "OLDEST"; default -> "NEWEST"; };
        Instant start = from == null || from.getValue() == null ? null : from.getValue().atStartOfDay().toInstant(ZoneOffset.UTC);
        Instant end = to == null || to.getValue() == null ? null : to.getValue().plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);
        if (start != null && end != null && !start.isBefore(end)) throw new IllegalArgumentException("Check the date range.");
        Long number = comparison == null || "Any".equals(comparison.getValue()) ? null : Long.valueOf(threshold.getText().strip());
        return new StatsFilter(name.getText(), start, end, sort, metric, number == null ? null : comparison.getValue(), number);
    }

    private Node registrations() {
        DatePicker from = DisplayDates.configure(new DatePicker()), to = DisplayDates.configure(new DatePicker());
        TextField name = search("Full name"); ChoiceBox<String> sort = order(); Label feedback = new Label();
        TableView<UserAccount> list = table(580, column("Full name", 200, UserAccount::getDisplayName),
                column("Username", 180, UserAccount::getUsername), column("Email", 280, UserAccount::getEmail),
                utcColumn("Registered UTC", 210, UserAccount::getCreatedAt));
        Runnable update = () -> {
            try {
                StatsFilter filter = filter(name, sort, from, to, null, null, null);
                ServiceTasks.latest(service, feedback, "Loading registrations…", () -> service.findRegistrations(filter),
                        rows -> { list.setItems(FXCollections.observableArrayList(rows)); feedback.setText(""); });
            } catch (IllegalArgumentException invalid) { feedback.setText(invalid.getMessage()); }
        };
        name.textProperty().addListener((o,a,b) -> update.run()); sort.valueProperty().addListener((o,a,b) -> update.run());
        from.valueProperty().addListener((o,a,b) -> update.run()); to.valueProperty().addListener((o,a,b) -> update.run()); update.run();
        Button refresh = new Button("Refresh");
        refresh.disableProperty().bind(feedback.disabledProperty());
        refresh.setOnAction(event -> update.run());
        return panel("Registrations in the selected UTC date range", new FlowPane(10, 10, from, to, name, sort, refresh), new VBox(10, feedback, list));
    }

    private Node friends() {
        TextField name = search("Full name"), number = search("Direct friend count");
        ChoiceBox<String> sort = order(), mode = compare(); Label feedback = new Label();
        TableView<FriendRow> list = table(580, column("Full name", 250, row -> row.user().getDisplayName()),
                column("Username", 210, row -> row.user().getUsername()),
                column("Direct friends", 160, row -> Long.toString(row.direct())),
                column("Within two steps", 240, row -> Long.toString(row.extended())),
                utcColumn("Registered UTC", 210, row -> row.user().getCreatedAt()));
        Runnable update = () -> {
            try {
                StatsFilter filter = filter(name, sort, null, null, "direct", mode, number);
                ServiceTasks.latest(service, feedback, "Loading friend counts…", () -> service.findFriendCounts(filter),
                        rows -> { list.setItems(FXCollections.observableArrayList(rows)); feedback.setText(""); });
            } catch (IllegalArgumentException invalid) { feedback.setText("Enter a whole-number threshold."); }
        };
        name.textProperty().addListener((o,a,b) -> update.run()); number.textProperty().addListener((o,a,b) -> update.run());
        sort.valueProperty().addListener((o,a,b) -> update.run()); mode.valueProperty().addListener((o,a,b) -> update.run()); update.run();
        return panel("Distinct accounts reachable in one or two steps", new HBox(10, name, sort, mode, number), new VBox(10, feedback, list));
    }

    private Node activity() {
        DatePicker from = DisplayDates.configure(new DatePicker()), to = DisplayDates.configure(new DatePicker());
        TextField name = search("Full name"), number = search("Threshold");
        ChoiceBox<String> sort = order(), mode = compare();
        ChoiceBox<String> metric = new ChoiceBox<>(FXCollections.observableArrayList("opens", "people", "groups")); metric.setValue("opens");
        Label feedback = new Label();
        TableView<ActivityRow> list = table(550, column("Full name", 220, row -> row.user().getDisplayName()),
                column("Username", 200, row -> row.user().getUsername()), column("App opens", 150, row -> Long.toString(row.opens())),
                column("People messaged", 190, row -> Long.toString(row.people())), column("Groups messaged", 160, row -> Long.toString(row.groups())));
        Runnable update = () -> {
            try {
                StatsFilter filter = filter(name, sort, from, to, metric.getValue(), mode, number);
                ServiceTasks.latest(service, feedback, "Loading activity…", () -> service.findActivity(filter),
                        rows -> { list.setItems(FXCollections.observableArrayList(rows)); feedback.setText(""); });
            } catch (IllegalArgumentException invalid) { feedback.setText("Check the dates and whole-number threshold."); }
        };
        name.textProperty().addListener((o,a,b) -> update.run()); number.textProperty().addListener((o,a,b) -> update.run());
        from.valueProperty().addListener((o,a,b) -> update.run()); to.valueProperty().addListener((o,a,b) -> update.run());
        sort.valueProperty().addListener((o,a,b) -> update.run()); mode.valueProperty().addListener((o,a,b) -> update.run());
        metric.valueProperty().addListener((o,a,b) -> update.run()); update.run();
        return panel("Users with activity in the selected UTC range", new FlowPane(10,10,from,to,name,sort,metric,mode,number),
                new VBox(10, feedback, list));
    }

    private Node charts() {
        int current = Year.now(ZoneOffset.UTC).getValue();
        Spinner<Integer> years = new Spinner<>(1, 9999, current); years.setEditable(true);
        Button load = new Button("Load year"); Label feedback = new Label(); VBox charts = new VBox(12);
        Runnable update = () -> {
            try {
                int year = Integer.parseInt(years.getEditor().getText().strip());
                if (year < 1 || year > 9999) throw new NumberFormatException();
                ServiceTasks.latest(service, feedback, "Loading twelve months…", () -> service.findMonths(year), rows -> {
                    BarChart<String,Number> registered = bar("Registrations by month", "Users");
                    BarChart<String,Number> opened = bar("Users opening the app", "Unique users");
                    XYChart.Series<String,Number> registrations = new XYChart.Series<>(), opens = new XYChart.Series<>();
                    for (MonthRow row : rows) {
                        registrations.getData().add(new XYChart.Data<>(Integer.toString(row.month()), row.registrations()));
                        opens.getData().add(new XYChart.Data<>(Integer.toString(row.month()), row.openingUsers()));
                    }
                    registered.getData().setAll(List.of(registrations)); opened.getData().setAll(List.of(opens));
                    charts.getChildren().setAll(registered, opened); feedback.setText("");
                });
            } catch (NumberFormatException invalid) { feedback.setText("Enter a year between 1 and 9999."); }
        };
        years.getEditor().setText(Integer.toString(current));
        years.valueProperty().addListener((o,a,b) -> update.run()); load.setOnAction(event -> update.run()); update.run();
        ScrollPane scroll = new ScrollPane(charts); scroll.setFitToWidth(true);
        return panel("Twelve months in UTC", new HBox(10, new Label("Year"), years, load), new VBox(10, feedback, scroll));
    }

    private static BarChart<String,Number> bar(String title, String quantity) {
        CategoryAxis x = new CategoryAxis(); x.setLabel("Month");
        NumberAxis y = new NumberAxis(); y.setLabel(quantity); y.setForceZeroInRange(true); y.setTickUnit(1);
        BarChart<String,Number> chart = new BarChart<>(x,y); chart.setTitle(title); chart.setLegendVisible(false);
        chart.setPrefHeight(300); chart.setAnimated(false); return chart;
    }
    private Node logins() {
        DatePicker from = DisplayDates.configure(new DatePicker()), to = DisplayDates.configure(new DatePicker()); TextField name = search("Username or full name");
        ChoiceBox<String> sort = new ChoiceBox<>(FXCollections.observableArrayList("Newest first", "Oldest first", "Username A-Z"));
        sort.setValue("Newest first");
        HBox filters = new HBox(10, new Label("From"), from, new Label("To"), to, name, sort);
        TableView<LoginEvent> list = table(580,
                utcColumn("Login time (UTC)", 290, LoginEvent::loggedInAt),
                column("Username", 230, e -> service.getUser(e.userId()).map(UserAccount::getUsername).orElse("Unknown")),
                column("Full name", 290, e -> service.getUser(e.userId()).map(UserAccount::getDisplayName).orElse("Unknown")));
        Label feedback = new Label();
        Runnable update = () -> {
            LocalDate lower = from.getValue(), upper = to.getValue();
            String query = name.getText().strip().toLowerCase(Locale.ROOT), order = sort.getValue();
            if (lower != null && upper != null && lower.isAfter(upper)) { feedback.setText("Check the date range."); return; }
            ServiceTasks.latest(service, feedback, "Loading logins…", () -> {
                try { service.loadLogins(); }
                catch (java.io.IOException error) { throw new IllegalStateException(error.getMessage(), error); }
                Comparator<LoginEvent> comparator = switch(order) {
                    case "Oldest first" -> Comparator.comparing(LoginEvent::loggedInAt);
                    case "Username A-Z" -> Comparator.comparing((LoginEvent row) -> service.getUser(row.userId()).map(UserAccount::getUsername).orElse(""));
                    default -> Comparator.comparing(LoginEvent::loggedInAt).reversed();
                };
                return service.getAllLoginHistory().stream().filter(row -> {
                    LocalDate date = row.loggedInAt().atZone(ZoneOffset.UTC).toLocalDate();
                    return (lower == null || !date.isBefore(lower)) && (upper == null || !date.isAfter(upper));
                }).filter(row -> service.getUser(row.userId()).map(user -> (user.getUsername() + " " + user.getDisplayName())
                        .toLowerCase(Locale.ROOT).contains(query)).orElse(false)).sorted(comparator.thenComparingLong(LoginEvent::id)).toList();
            }, rows -> { list.setItems(FXCollections.observableArrayList(rows)); feedback.setText(""); });
        };
        name.textProperty().addListener((o,a,b)->update.run()); from.valueProperty().addListener((o,a,b)->update.run());
        to.valueProperty().addListener((o,a,b)->update.run()); sort.valueProperty().addListener((o,a,b)->update.run()); update.run();
        return panel("System-wide login history, showing event time and identity", filters, new VBox(10, feedback, list));
    }
}
