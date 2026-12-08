package com.chatsystem.user.controller.report;

import com.chatsystem.shared.mock.MockFixtures;
import com.chatsystem.shared.model.Message;
import com.chatsystem.shared.model.status.ReportStatus;
import com.chatsystem.user.*;
import com.chatsystem.user.navigation.*;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.stage.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class UserReportWorkflowControllerTest extends JavaFxTestSupport {
    @Test void reportPickerUpdatesWhenMessagesArriveOrAreHidden() throws Exception {
        onFx(() -> {
            var context = TestContexts.create();
            context.auth().login(MockFixtures.DEMO_EMAIL, MockFixtures.DEMO_PASSWORD, false);
            for (var conversation : java.util.List.copyOf(context.chat().getConversations())) {
                assertTrue(context.chat().clearHistory(conversation.getId()).isSuccess());
            }
            Stage stage = new Stage();
            Stage dialog = null;
            try {
                var nav = new UserNavigator(stage, context);
                nav.start();
                dialog = nav.showDialog("/fxml/dialogs/new-report.fxml", "New report");
                @SuppressWarnings("unchecked")
                var choices = (ComboBox<Message>) dialog.getScene().lookup("#messageChoice");
                var submit = control(dialog, "submitReportButton", Button.class);
                var empty = label(dialog, "emptyMessageLabel");
                assertTrue(empty.isVisible());
                assertTrue(choices.isDisabled());
                assertTrue(submit.isDisabled());

                long id = MockFixtures.DIRECT_CONVERSATION_ID;
                context.store().createMockMessage(id, MockFixtures.DEMO_USER_ID, "My own message");
                assertTrue(choices.getItems().isEmpty());
                var incoming = context.store().createMockMessage(id, 2, "Message loaded after opening");
                assertEquals(java.util.List.of(incoming), choices.getItems());
                assertFalse(empty.isVisible());
                assertFalse(choices.isDisabled());
                assertFalse(submit.isDisabled());
                assertTrue(choices.getConverter().toString(incoming).contains(incoming.getContent()));

                choices.setValue(incoming);
                var next = context.store().createMockMessage(id, 2, "Another incoming message");
                assertSame(incoming, choices.getValue());
                assertTrue(context.chat().hideMessage(incoming.getId()).isSuccess());
                assertNull(choices.getValue());
                assertEquals(java.util.List.of(next), choices.getItems());
            } finally {
                if (dialog != null) dialog.close();
                stage.close();
                context.close();
            }
        });
    }

    @Test void reportSubmissionSearchAndDetailNavigationAreInteractive() throws Exception { onFx(() -> {
        var context=com.chatsystem.user.TestContexts.create();context.auth().login(MockFixtures.DEMO_EMAIL,MockFixtures.DEMO_PASSWORD,false);var stage=new Stage();
        try { var navigator=new UserNavigator(stage,context);navigator.start();navigator.navigate(ViewRequest.of(UserRoute.SPAM_REPORTS));
            ListView<?> list=control(stage,"reportList",ListView.class);assertEquals(2,list.getItems().size());click(stage,"newReportButton");
            Window dialog=Window.getWindows().stream().filter(w->w!=stage&&w.isShowing()).findFirst().orElseThrow();click(dialog,"submitReportButton");assertFalse(label(dialog,"feedbackLabel").getText().isBlank());
            @SuppressWarnings("unchecked") ComboBox<com.chatsystem.shared.model.Message> messageChoice=(ComboBox<com.chatsystem.shared.model.Message>)dialog.getScene().getRoot().lookup("#messageChoice");
            assertFalse(messageChoice.getItems().isEmpty());messageChoice.getSelectionModel().selectFirst();text(dialog,"reasonField").setText("Repeated unwanted message");click(dialog,"submitReportButton");assertEquals(3,context.reports().getReports().size());
            text(stage,"reportSearchField").setText("unwanted");click(stage,"searchReportsButton");assertFalse(list.getItems().isEmpty());list.getSelectionModel().selectFirst();click(stage,"openReportButton");
            long reportId=((ViewRequest.ReportId)navigator.currentRequest().entityId().orElseThrow()).value();var report=context.reports().getReports().stream().filter(r->r.getId()==reportId).findFirst().orElseThrow();
            report.review(ReportStatus.REVIEWED,"Reviewed in test");assertEquals("REVIEWED",label(stage,"reportStatusLabel").getText());click(stage,"backToReportsButton");
            text(stage,"reportSearchField").setText("never-match");click(stage,"searchReportsButton");assertTrue(control(stage,"reportList",ListView.class).getItems().isEmpty());
            assertTrue(context.reports().submitReport(1001,2,"never-match newly submitted").isSuccess());assertEquals(1,control(stage,"reportList",ListView.class).getItems().size());
        } finally {Window.getWindows().stream().filter(w->w!=stage).toList().forEach(Window::hide);stage.close();}
    }); }
    private static void click(Stage s,String id){control(s,id,Button.class).fire();}private static void click(Window w,String id){((Button)w.getScene().getRoot().lookup("#"+id)).fire();}
    private static TextInputControl text(Stage s,String id){return control(s,id,TextInputControl.class);}private static TextInputControl text(Window w,String id){return(TextInputControl)w.getScene().getRoot().lookup("#"+id);}private static Label label(Stage s,String id){return control(s,id,Label.class);}private static Label label(Window w,String id){return(Label)w.getScene().getRoot().lookup("#"+id);}private static <T extends Node>T control(Stage s,String id,Class<T> type){Node n=s.getScene().getRoot().lookup("#"+id);assertNotNull(n,id);return type.cast(n);}
}
