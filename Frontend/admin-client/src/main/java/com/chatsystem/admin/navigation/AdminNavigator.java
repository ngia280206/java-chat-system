package com.chatsystem.admin.navigation;

import com.chatsystem.admin.*; import com.chatsystem.admin.controller.AdminShellController; import com.chatsystem.admin.ui.FxmlViewLoader;
import com.chatsystem.admin.controller.*;
import javafx.beans.property.*; import javafx.scene.*; import javafx.scene.control.Label; import javafx.scene.layout.StackPane; import javafx.stage.Stage; import java.util.*;
public final class AdminNavigator implements AutoCloseable {
    private final Stage stage; private final FxmlViewLoader views; private final ReadOnlyObjectWrapper<ViewRequest> current=new ReadOnlyObjectWrapper<>(); private Parent shell; private AdminShellController shellController; private DisposableController contentController; private Long moderationGroupFilter;
    private final AdminApplicationContext context;
    public AdminNavigator(Stage stage,AdminApplicationContext context){this.context = context; this.stage=Objects.requireNonNull(stage);views=new FxmlViewLoader(Objects.requireNonNull(context),this);
        context.session().authenticatedProperty().addListener((observable, before, authenticated) -> {
            if (!authenticated) showLogin();
        });
    }
    @Override public void close() {
        if (contentController != null) contentController.dispose();
        contentController = null;
        javafx.stage.Window.getWindows().stream().filter(window -> window instanceof Stage dialog && dialog.getOwner() == stage)
                .toList().forEach(javafx.stage.Window::hide);
        shell = null; shellController = null;
    }
    public boolean entitiesAvailable() { return context.entities().isAvailable(); }
    public String stylesheet() { return views.resource("/css/dark.css").toExternalForm(); }
    public void showEntities() { if (hasAdminSession()) com.chatsystem.admin.ui.EntityManagementDialog.show(context.entities(), stage, stylesheet()); }
    public void start() {
        if (hasAdminSession()) showDashboard();
        else showLogin();
    }
    private boolean hasAdminSession() {
        var user = context.session().getCurrentUser();
        return user != null && "ADMIN".equals(user.getSystemRole());
    }
    public void showDashboard() { navigate(ViewRequest.of(AdminRoute.DASHBOARD)); }
    public void showLogin() {
        javafx.stage.Window.getWindows().stream().filter(window -> window instanceof Stage dialog && dialog.getOwner() == stage)
                .toList().forEach(javafx.stage.Window::hide);
        if (contentController != null) contentController.dispose();
        contentController = null;
        shell = null;
        shellController = null;
        moderationGroupFilter = null;
        var login = views.load("/fxml/auth/login.fxml");
        var scene = new Scene(login.root(), 1240, 780);
        scene.getStylesheets().add(views.resource("/css/dark.css").toExternalForm());
        stage.setResizable(false);
        stage.setScene(scene);
        stage.sizeToScene();
        current.set(ViewRequest.of(AdminRoute.LOGIN));
    }
    public ViewRequest currentRequest(){return current.get();} public ReadOnlyObjectProperty<ViewRequest> currentRequestProperty(){return current.getReadOnlyProperty();}
    public void showModerationForGroup(long groupId){if(groupId<=0)throw new IllegalArgumentException("Group ID must be positive");moderationGroupFilter=groupId;navigate(ViewRequest.of(AdminRoute.MODERATION));}
    public OptionalLong moderationGroupFilter(){return moderationGroupFilter==null?OptionalLong.empty():OptionalLong.of(moderationGroupFilter);}
    public void navigate(ViewRequest request){
        if (request.route() == AdminRoute.LOGIN || !hasAdminSession()) { showLogin(); return; }
        if(request.route()!=AdminRoute.MODERATION&&request.route()!=AdminRoute.WARNING_DETAILS)moderationGroupFilter=null;if(shell==null){var loaded=views.load("/fxml/shell/admin-shell.fxml");shell=loaded.root();shellController=(AdminShellController)loaded.controller();}if(contentController!=null){contentController.dispose();contentController=null;} Parent content=routeContent(request);shellController.show(request,content);if(stage.getScene()==null || stage.getScene().getRoot()!=shell){Scene scene=new Scene(shell,1480,920);scene.getStylesheets().add(views.resource("/css/dark.css").toExternalForm());stage.setResizable(false);stage.setScene(scene);stage.sizeToScene();}shell.applyCss();current.set(request);}
    public void navigateGeneralModeration(){moderationGroupFilter=null;navigate(ViewRequest.of(AdminRoute.MODERATION));}
    private Parent routeContent(ViewRequest request){
        String name=switch(request.route()){case LOGIN->throw new IllegalStateException("Login has its own scene");case DASHBOARD->"dashboard";case ANALYTICS->"analytics";case USERS->"users";case USER_DETAILS->"user-details";case GROUPS->"groups";case GROUP_DETAILS->"group-details";case MODERATION->"moderation";case WARNING_DETAILS->"warning-detail";};
        if(name!=null){var loaded=views.load("/fxml/views/"+name+".fxml");if(loaded.controller() instanceof DisposableController disposable)contentController=disposable;long id=request.entityId().map(ViewRequest.EntityId::value).orElse(0L);if(loaded.controller() instanceof UserDetailsController c)c.present(id);if(loaded.controller() instanceof GroupDetailsController c)c.present(id);if(loaded.controller() instanceof WarningDetailController c)c.present(id);loaded.root().setUserData(request);return loaded.root();}
        Label label=new Label(request.route().title());label.getStyleClass().add("page-title");StackPane pane=new StackPane(label);pane.getStyleClass().add("app-root");pane.setUserData(request);return pane;}
}
