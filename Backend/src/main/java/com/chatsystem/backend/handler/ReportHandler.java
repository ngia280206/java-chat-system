package com.chatsystem.backend.handler;

import java.util.Map;

import com.chatsystem.backend.model.ReportInfo;
import com.chatsystem.backend.protocol.ApiRequest;
import com.chatsystem.backend.protocol.ApiResponse;
import com.chatsystem.backend.service.ReportService;

public class ReportHandler {
    private final ReportService reports;

    public ReportHandler(ReportService reports) {
        this.reports = reports;
    }

    public ApiResponse handle(ApiRequest request) {
        String requestId = request.getRequestId();
        String type = request.getType();
        if (type == null || type.isBlank()) {
            return new ApiResponse(requestId, false, null, "INVALID_REQUEST_TYPE", "Thiếu loại yêu cầu.");
        }
        String token = request.getToken();
        Map<String, Object> payload = request.getPayload() == null ? Map.of() : request.getPayload();
        try {
            Map<String, Object> data;
            switch (type) {
                case "REPORT_SUBMIT":
                    data = Map.of("report", reports.submit(token, HandlerSupport.id(payload, "messageId"),
                            HandlerSupport.text(payload, "reason")).toMap());
                    break;
                case "REPORT_MINE":
                    data = Map.of("reports", reports.mine(token, HandlerSupport.reportFilter(payload)).stream().map(ReportInfo::toMap).toList());
                    break;
                case "REPORT_GET":
                    data = Map.of("report", reports.getMine(token, HandlerSupport.id(payload, "reportId")).toMap());
                    break;
                case "ADMIN_REPORTS":
                    data = Map.of("reports", reports.search(token, HandlerSupport.reportFilter(payload)).stream().map(ReportInfo::toMap).toList());
                    break;
                case "ADMIN_REPORT_GET":
                    data = reports.getReport(token, HandlerSupport.id(payload, "reportId"));
                    break;
                case "ADMIN_REPORT_MODERATE":
                    data = Map.of("report", reports.moderate(token, HandlerSupport.id(payload, "reportId"),
                            HandlerSupport.text(payload, "action"), HandlerSupport.text(payload, "notes")).toMap());
                    break;
                default:
                    return new ApiResponse(requestId, false, null, "INVALID_REQUEST_TYPE", "Invalid request type: " + type);
            }
            return new ApiResponse(requestId, true, data, null, null);
        } catch (Exception failure) {
            return HandlerSupport.failure(requestId, type, failure);
        }
    }
}
