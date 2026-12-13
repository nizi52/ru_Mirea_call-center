package ru.mirea.callcenter.service;

import ru.mirea.callcenter.exception.BusinessException;
import ru.mirea.callcenter.exception.EntityNotFoundException;
import ru.mirea.callcenter.model.Client;
import ru.mirea.callcenter.repository.ClientRepository;

import java.sql.SQLException;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

public class ClientService {
    private final ClientRepository repository;

    public ClientService(ClientRepository repository) {
        this.repository = repository;
    }

    /* enum */

    public enum SearchField {
        FULL_NAME, PHONE, EMAIL
    }

    public enum SortField {
        ID, FULL_NAME, PHONE, EMAIL
    }


    public enum SortDirection {
        ASC, DESC
    }

    /* crud */

    public List<Client> getAll() throws SQLException {
        return repository.findAll();
    }

    public Client getById(int id) throws SQLException {
        return repository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Клиент с ID " + id + " не найден."));
    }

    public Client create(Client client) throws SQLException {
        validate(client);
        return repository.save(client);
    }

    public Client update(Client client) throws SQLException {
        getById(client.getId());
        validate(client);
        return repository.save(client);
    }

    public void delete(int id) throws SQLException {
        getById(id);
        int appeals = repository.countAppeals(id);
        if (appeals > 0)
            throw new BusinessException(
                    "Нельзя удалить клиента: с ним связаны обращения (" + appeals + "). Сначала удалите их.");
        if (!repository.deleteById(id))
            throw new EntityNotFoundException("Клиент с ID " + id + " не найден.");
    }

    /* поиск */
    public List<Client> search(String query) throws SQLException {
        return search(query, EnumSet.allOf(SearchField.class), SortField.ID, SortDirection.ASC);
    }
    public List<Client> search(String query, EnumSet<SearchField> fields) throws SQLException {
        return search(query, fields, SortField.ID, SortDirection.ASC);
    }
    public List<Client> search(String query,
                               EnumSet<SearchField> fields,
                               SortField sortField,
                               SortDirection direction) throws SQLException {

        // Если ни одна галочка не стоит — ищем по всем полям
        final EnumSet<SearchField> effectiveFields =
                (fields == null || fields.isEmpty())
                        ? EnumSet.allOf(SearchField.class)
                        : EnumSet.copyOf(fields); // ← финальная копия для лямбды

        String q = Text.normalize(query);

        return repository.findAll().stream()
                .filter(c -> q.isEmpty() || matchesAny(c, q, effectiveFields))
                .sorted(getComparator(sortField, direction))
                .toList();
    }

    /**
     * есть ли хотябы один q.
     */
    private boolean matchesAny(Client c, String q, EnumSet<SearchField> fields) {
        for (SearchField f : fields) {
            switch (f) {
                case FULL_NAME -> { if (Text.contains(c.getFullName(), q)) return true; }
                case PHONE     -> { if (Text.contains(c.getPhone(), q))    return true; }
                case EMAIL     -> { if (Text.contains(c.getEmail(), q))    return true; }
            }
        }
        return false;
    }

    private Comparator<Client> getComparator(SortField field, SortDirection direction) {
        Comparator<Client> comparator = switch (field) {
            case ID -> Comparator.comparingInt(Client::getId);
            case FULL_NAME -> Comparator.comparing(
                    Client::getFullName, Comparator.nullsLast(String::compareToIgnoreCase));
            case PHONE -> Comparator.comparing(
                    Client::getPhone, Comparator.nullsLast(String::compareTo));
            case EMAIL -> Comparator.comparing(
                    Client::getEmail, Comparator.nullsLast(String::compareToIgnoreCase));
        };
        return direction == SortDirection.DESC ? comparator.reversed() : comparator;
    }

    /* валидация */

    private void validate(Client client) throws SQLException {
        String name  = Text.trim(client.getFullName());
        String phone = Text.trim(client.getPhone());
        String email = Text.trim(client.getEmail());

        if (name.isEmpty())
            throw new BusinessException("fullName", "Укажите ФИО клиента.");
        if (name.length() > 150)
            throw new BusinessException("fullName", "ФИО не длиннее 150 символов.");
        if (phone.isEmpty())
            throw new BusinessException("phone", "Укажите телефон клиента.");
        if (!phone.matches("\\+?[0-9 ()-]{5,30}"))
            throw new BusinessException("phone",
                    "Телефон: только цифры, пробелы, скобки, дефис и «+» в начале (5–30 символов).");
        if (!email.isEmpty() && (email.length() > 150 || !email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")))
            throw new BusinessException("email", "Некорректный e-mail.");

        boolean phoneTaken = repository.findAll().stream()
                .anyMatch(c -> c.getPhone().trim().equals(phone) && !c.getId().equals(client.getId()));
        if (phoneTaken)
            throw new BusinessException("phone", "Клиент с таким телефоном уже есть.");

        client.setFullName(name);
        client.setPhone(phone);
        client.setEmail(email.isEmpty() ? null : email);
    }
}