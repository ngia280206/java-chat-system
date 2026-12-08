package com.chatsystem.shared.remote;

import java.io.IOException;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.Supplier;
import com.chatsystem.shared.model.SpamReport;
import com.chatsystem.shared.model.status.ReportStatus;
import com.chatsystem.shared.network.ApiClient;
import com.chatsystem.shared.service.ReportService;
import com.chatsystem.shared.validation.ValidationResult;
import javafx.collections.*;

public final class RemoteReportService extends RemoteService implements ReportService {
    private final ObservableList<SpamReport> reports = FXCollections.observableArrayList(
            report -> new javafx.beans.Observable[] { report.statusProperty(), report.reviewNotesProperty() });
    private final ObservableList<SpamReport> view = FXCollections.unmodifiableObservableList(reports);
    private final Map<Long, SpamReport> byId = new java.util.concurrent.ConcurrentHashMap<>();

    public RemoteReportService(ApiClient client, Supplier<String> token, Consumer<Runnable> publish) {
        super(client, token, publish);
    }

    @Override public ObservableList<SpamReport> getReports() { return view; }

    private SpamReport remember(SpamReport incoming) {
        SpamReport known = byId.putIfAbsent(incoming.getId(), incoming);
        if (known == null) { reports.add(incoming); return incoming; }
        known.synchronize(incoming.getStatus(), incoming.getReviewNotes(), incoming.getAction(), incoming.getReportedUsername());
        return known;
    }

    @Override public void refresh() throws IOException {
        Scope scope = sessionScope();
        List<SpamReport> all = new ArrayList<>();
        int page = 0;
        while (true) {
            List<SpamReport> next = read(request(scope, "REPORT_MINE", Map.of("page", page++, "pageSize", 200)));
            all.addAll(next);
            if (next.size() < 200) break;
        }
        apply(scope, () -> {
            for (SpamReport report : all) remember(report);
        });
    }

    @Override public void refreshReport(long id) throws IOException {
        Scope scope = sessionScope();
        SpamReport report = RemoteData.report(object(request(scope, "REPORT_GET", Map.of("reportId", id)).get("report")));
        apply(scope, () -> remember(report));
    }

    @Override public ValidationResult<SpamReport> submitReport(long messageId, long reportedUserId, String reason) {
        try {
            Scope scope = sessionScope();
            SpamReport report = RemoteData.report(object(request(scope, "REPORT_SUBMIT",
                    Map.of("messageId", messageId, "reason", reason)).get("report")));
            var saved = new java.util.concurrent.atomic.AtomicReference<>(report);
            apply(scope, () -> saved.set(remember(report)));
            return ValidationResult.success(saved.get());
        } catch (IOException | RuntimeException error) { return failure(error); }
    }

    @Override public List<SpamReport> searchReports(String query, ReportStatus status, ReportSort sort, int page, int pageSize) {
        try {
            Scope scope = sessionScope();
            Map<String, Object> payload = new HashMap<>();
            payload.put("query", query); payload.put("status", status == null ? null : status.name());
            payload.put("sort", sort.name()); payload.put("page", page); payload.put("pageSize", pageSize);
            List<SpamReport> found = read(request(scope, "REPORT_MINE", payload));
            var saved = new java.util.concurrent.atomic.AtomicReference<List<SpamReport>>(found);
            apply(scope, () -> saved.set(found.stream().map(this::remember).toList()));
            return saved.get();
        } catch (IOException error) { throw new IllegalStateException(error.getMessage(), error); }
    }

    private List<SpamReport> read(Map<?, ?> data) throws IOException {
        List<SpamReport> result = new ArrayList<>();
        for (Object value : list(data, "reports")) result.add(RemoteData.report(object(value)));
        return result;
    }

    public void clear() { reset(() -> { reports.clear(); byId.clear(); }); }
}
