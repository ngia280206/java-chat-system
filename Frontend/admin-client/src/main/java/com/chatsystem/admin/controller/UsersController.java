package com.chatsystem.admin.controller;

import com.chatsystem.admin.navigation.*;
import com.chatsystem.admin.ui.*;
import com.chatsystem.admin.ui.cell.AdminUserCell;
import com.chatsystem.shared.model.UserAccount;
import com.chatsystem.shared.model.status.UserStatus;
import com.chatsystem.shared.service.AdminService;
import com.chatsystem.shared.remote.RemoteService;
import com.chatsystem.shared.ui.ServiceTasks;
import javafx.collections.*;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.StackPane;
import java.util.*;

public final class UsersController implements DisposableController {
    private final AdminService service;
    private final AdminNavigator navigator;
    private final ObservableList<UserAccount> results = FXCollections.observableArrayList();
    private final javafx.beans.InvalidationListener refreshListener = ignored -> refresh();
    private final javafx.beans.InvalidationListener metricsListener = ignored -> refreshMetrics();
    private String query = "";
    private UserStatus status;
    private AdminService.UserSort sort = AdminService.UserSort.RECENT_LOGIN;
    private int page;
    private boolean more, disposed, recentLoginOnly;
    private static final int PAGE_SIZE = 6;
    private record Page(List<UserAccount> users, boolean more) { }
    @FXML private Button entitiesButton;
    @FXML private TextField searchField;
    @FXML private ListView<UserAccount> userList;
    @FXML private Label emptyLabel, totalMetric, activeMetric, restrictedMetric, feedbackLabel;
    @FXML private Button previousButton, nextButton, downloadButton, addButton;
    @FXML private MenuButton sortButton, filterButton;
    @FXML private StackPane downloadWrapper;

    public UsersController(AdminService service, AdminNavigator navigator) {
        this.service = service; this.navigator = navigator;
        service.metricsProperty().addListener(metricsListener);
        if (!(service instanceof RemoteService)) {
            service.getUsers().addListener(refreshListener);
            service.getUsers().forEach(user -> user.statusProperty().addListener(refreshListener));
            refresh();
        }
    }

    @FXML private void initialize() {
        entitiesButton.setVisible(navigator.entitiesAvailable()); entitiesButton.setManaged(navigator.entitiesAvailable());
        entitiesButton.setOnAction(event -> navigator.showEntities());
        userList.setItems(results);
        userList.setCellFactory(view -> new AdminUserCell(this::open));
        searchField.textProperty().addListener((obs, before, value) -> setQuery(value));
        previousButton.setOnAction(event -> previous());
        nextButton.setOnAction(event -> next());
        addButton.setOnAction(event -> { AdminAccountDialogs.showEditor(service, null, navigator.stylesheet()); refresh(); });
        for (var value : AdminService.UserSort.values()) {
            MenuItem item = new MenuItem(label(value));
            item.setOnAction(event -> setSort(value)); sortButton.getItems().add(item);
        }
        MenuItem all = new MenuItem("All statuses");
        all.setOnAction(event -> { recentLoginOnly = false; setStatus(null); }); filterButton.getItems().add(all);
        for (var value : UserStatus.values()) {
            MenuItem item = new MenuItem(label(value));
            item.setOnAction(event -> { recentLoginOnly = false; setStatus(value); }); filterButton.getItems().add(item);
        }
        MenuItem recent = new MenuItem("Logged in within 30 days");
        recent.setOnAction(event -> { recentLoginOnly = true; status = null; page = 0; refresh(); });
        filterButton.getItems().add(recent);
        DisabledControlSupport.install(downloadButton, downloadWrapper, "User CSV export is unavailable.");
        refresh();
    }

    public ObservableList<UserAccount> results() { return FXCollections.unmodifiableObservableList(results); }
    public void setQuery(String value) { query = Objects.requireNonNullElse(value, ""); page = 0; refresh(); }
    public void setStatus(UserStatus value) { status = value; page = 0; refresh(); }
    public void setSort(AdminService.UserSort value) { sort = Objects.requireNonNull(value); page = 0; refresh(); }
    public boolean previous() { if (page == 0) return false; page--; refresh(); return true; }
    public boolean next() { if (!more) return false; page++; refresh(); return true; }
    public void open(long id) { navigator.navigate(ViewRequest.user(id)); }

    private void refresh() {
        if (disposed) return;
        String text = query; UserStatus selectedStatus = status; var order = sort; int selectedPage = page; boolean recent = recentLoginOnly;
        Runnable local = () -> render(find(text, selectedStatus, order, selectedPage, recent));
        if (!(service instanceof RemoteService)) { local.run(); return; }
        if (feedbackLabel == null) return;
        ServiceTasks.latest(service, feedbackLabel, "Loading users…",
                () -> find(text, selectedStatus, order, selectedPage, recent), this::render);
    }

    private Page find(String text, UserStatus selectedStatus, AdminService.UserSort order, int selectedPage, boolean recent) {
        if (recent) {
            try { service.loadLogins(); }
            catch (java.io.IOException error) { throw new IllegalStateException(error.getMessage(), error); }
            java.time.Instant now = service instanceof RemoteService ? java.time.Instant.now() : com.chatsystem.shared.mock.MockFixtures.REFERENCE_TIME;
            java.time.Instant cutoff = now.minus(30, java.time.temporal.ChronoUnit.DAYS);
            Set<Long> loggedIn = new HashSet<>();
            service.getAllLoginHistory().stream().filter(event -> !event.loggedInAt().isBefore(cutoff)).forEach(event -> loggedIn.add(event.userId()));
            List<UserAccount> all = new ArrayList<>();
            for (int nextPage = 0; ; nextPage++) {
                List<UserAccount> next = service.searchUsers(text, selectedStatus, order, nextPage, 200);
                next.stream().filter(user -> loggedIn.contains(user.getId())).forEach(all::add);
                if (next.size() < 200) break;
            }
            int first = Math.min(selectedPage * PAGE_SIZE, all.size()), last = Math.min(first + PAGE_SIZE, all.size());
            return new Page(all.subList(first, last), last < all.size());
        }
        List<UserAccount> found = service.searchUsers(text, selectedStatus, order, selectedPage, PAGE_SIZE);
        boolean hasNext = found.size() == PAGE_SIZE
                && !service.searchUsers(text, selectedStatus, order, selectedPage + 1, PAGE_SIZE).isEmpty();
        return new Page(found, hasNext);
    }

    private void render(Page found) {
        if (disposed) return;
        more = found.more();
        results.setAll(found.users());
        if (previousButton == null) return;
        previousButton.setDisable(page == 0); nextButton.setDisable(!more);
        emptyLabel.setVisible(results.isEmpty()); emptyLabel.setManaged(results.isEmpty());
        sortButton.setText("Sort " + label(sort)); filterButton.setText(recentLoginOnly ? "Logged in within 30 days" : status == null ? "All statuses" : label(status));
        refreshMetrics(); feedbackLabel.setText("");
    }

    private void refreshMetrics() {
        if (totalMetric == null || disposed) return;
        var metrics = service.getMetrics();
        totalMetric.setText(Long.toString(metrics.totalUsers())); activeMetric.setText(Long.toString(metrics.activeUsers()));
        restrictedMetric.setText(Long.toString(metrics.lockedUsers()));
    }

    private static String label(Enum<?> value) { return value.name().toLowerCase().replace('_', ' '); }
    @Override public void dispose() {
        disposed = true;
        service.metricsProperty().removeListener(metricsListener);
        service.getUsers().removeListener(refreshListener);
        service.getUsers().forEach(user -> user.statusProperty().removeListener(refreshListener));
    }
}
