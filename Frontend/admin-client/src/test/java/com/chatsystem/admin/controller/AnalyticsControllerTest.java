package com.chatsystem.admin.controller;
import com.chatsystem.admin.JavaFxTestSupport;
import com.chatsystem.admin.TestContexts;
import com.chatsystem.shared.service.AdminService;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.lang.reflect.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class AnalyticsControllerTest extends JavaFxTestSupport {
 @Test void refreshRequeriesBackendWithTheCurrentFiltersAndReportsFailures() throws Exception { onFx(() -> {
  var calls = new ArrayList<AdminService.StatsFilter>();
  var delegate = TestContexts.create().admin();
  boolean[] fail = {false};
  AdminService service = (AdminService) Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{AdminService.class},(p,m,a)-> {
   if(m.getName().equals("findRegistrations")) {calls.add((AdminService.StatsFilter)a[0]);if(fail[0]) throw new IllegalStateException("Registration service unavailable");}
   try {return m.invoke(delegate,a);} catch(InvocationTargetException e){throw e.getCause();}
  });
  var controller = new AnalyticsController(service);
  var method = AnalyticsController.class.getDeclaredMethod("registrations"); method.setAccessible(true);
  VBox panel = (VBox)method.invoke(controller); HBox filters = (HBox)panel.getChildren().get(1);
  var from=(DatePicker)filters.getChildren().get(0);var to=(DatePicker)filters.getChildren().get(1);
  var name=(TextField)filters.getChildren().get(2);var sort=(ChoiceBox<String>)filters.getChildren().get(3);
  from.setValue(LocalDate.of(2026,12,4)); to.setValue(LocalDate.of(2026,12,5)); name.setText("Alex");sort.setValue("Name A-Z");
  var before=calls.get(calls.size()-1);int count=calls.size();
  assertEquals(Instant.parse("2026-12-04T00:00:00Z"),before.from());
  assertEquals(Instant.parse("2026-12-06T00:00:00Z"),before.until());
  assertEquals("Alex",before.query()); assertEquals("NAME",before.sort());
  var refresh=filters.getChildren().stream().filter(Button.class::isInstance).map(Button.class::cast).filter(b->b.getText().equals("Refresh")).findFirst().orElseThrow();
  refresh.fire();assertEquals(count+1,calls.size());assertEquals(before,calls.get(calls.size()-1));
  assertEquals("04/12/2026",from.getConverter().toString(from.getValue()));
  fail[0]=true;refresh.fire();
  var feedback=(Label)((VBox)panel.getChildren().get(2)).getChildren().get(0);
  assertEquals("Registration service unavailable",feedback.getText());assertFalse(refresh.isDisabled());
  return null;
 });}
}
