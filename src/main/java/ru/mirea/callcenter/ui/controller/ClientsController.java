package ru.mirea.callcenter.ui.controller;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.ListChangeListener;
import javafx.fxml.FXML;
import javafx.scene.control.CheckBox;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import ru.mirea.callcenter.model.Client;
import ru.mirea.callcenter.service.ClientService;
import ru.mirea.callcenter.service.ClientService.SearchField;
import ru.mirea.callcenter.service.ClientService.SortField;
import ru.mirea.callcenter.service.ClientService.SortDirection;
import ru.mirea.callcenter.ui.AppContext;
import ru.mirea.callcenter.ui.util.WindowFactory;

import java.util.EnumSet;
import java.util.List;

public class ClientsController extends CrudTabController<Client> {
    private final ClientService clientService = AppContext.clients();

    @FXML private TableColumn<Client, Integer> idColumn;
    @FXML private TableColumn<Client, String>  nameColumn;
    @FXML private TableColumn<Client, String>  phoneColumn;
    @FXML private TableColumn<Client, String>  emailColumn;

    // Новые чекбоксы из FXML
    @FXML private CheckBox cbName;
    @FXML private CheckBox cbPhone;
    @FXML private CheckBox cbEmail;

    // Текущие параметры сортировки
    private SortField     currentSortField = SortField.ID;
    private SortDirection currentSortDir   = SortDirection.ASC;

    @Override
    protected void setupColumns() {
        idColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getId()));
        nameColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getFullName()));
        phoneColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getPhone()));
        emailColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getEmail()));
    }

    /**
     * Вызывается FXMLLoader после инъекции полей.
     * ВАЖНО: если у CrudTabController есть свой initialize(), обязательно вызови super.initialize() первой строкой.
     */
    @FXML
    private void initialize() {

        cbName.selectedProperty().addListener((obs, o, n) -> reload());
        cbPhone.selectedProperty().addListener((obs, o, n) -> reload());
        cbEmail.selectedProperty().addListener((obs, o, n) -> reload());

        table.getSortOrder().addListener((ListChangeListener<TableColumn<Client, ?>>) change -> {
            if (change.next() && (change.wasAdded() || change.wasReplaced())) {
                applySortFromHeader();
            }
        });
    }

    private void applySortFromHeader() {
        List<TableColumn<Client, ?>> order = table.getSortOrder();
        if (order.isEmpty()) return;

        TableColumn<Client, ?> col = order.get(0);
        if (col == idColumn)        currentSortField = SortField.ID;
        else if (col == nameColumn) currentSortField = SortField.FULL_NAME;
        else if (col == phoneColumn) currentSortField = SortField.PHONE;
        else if (col == emailColumn) currentSortField = SortField.EMAIL;

        currentSortDir = (col.getSortType() == TableColumn.SortType.ASCENDING)
                ? SortDirection.ASC : SortDirection.DESC;

        reload();
    }

    @FXML
    protected void onResetFilters() {  // ← было private, стало protected
        cbName.setSelected(true);
        cbPhone.setSelected(true);
        cbEmail.setSelected(true);
        currentSortField = SortField.ID;
        currentSortDir   = SortDirection.ASC;
        table.getSortOrder().clear();
        super.onResetFilters(); // вызываем родительский, если он что-то делает с полем поиска
        reload();
    }

    @Override
    protected List<Client> load(String query) throws Exception {
        EnumSet<SearchField> fields = EnumSet.noneOf(SearchField.class);
        if (cbName.isSelected())  fields.add(SearchField.FULL_NAME);
        if (cbPhone.isSelected()) fields.add(SearchField.PHONE);
        if (cbEmail.isSelected()) fields.add(SearchField.EMAIL);

        return clientService.search(query, fields, currentSortField, currentSortDir);
    }

    @Override
    protected boolean openForm(Client editing) throws Exception {
        ClientFormController form = WindowFactory.openModal(window(), "client-form.fxml",
                editing == null ? "Новый клиент" : "Редактирование клиента", f -> f.setClient(editing));
        return form.getSaved() != null;
    }

    @Override
    protected void delete(Client item) throws Exception { clientService.delete(item.getId()); }

    @Override
    protected String describe(Client item) { return "клиента «" + item.getFullName() + "»"; }

    @Override
    protected String countText(int count) { return "Клиентов: " + count; }
}