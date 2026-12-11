package billing;

import exception.RentNotFoundException;
import exception.InvalidEmailException;
import exception.DuplicateRentException;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import model.Rent;
import repository.RentRepository;
import servise.NotificationService;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.regex.Pattern;
import java.util.HashSet;
import java.util.Set;

@RequiredArgsConstructor
public class CampingStore {
    private final NotificationService notificationService;
    private final RentRepository repository;
    private final Set<String> paidEmails = new HashSet<>();

    public void registerRent(String email, Rent rent) throws InvalidEmailException {
        if (email == null) {
            throw new InvalidEmailException("Email не может быть пустым");
        }

        String EMAIL_REGEX = "^(?=.{1,254}$)(?=.{1,64}@)[A-Za-zА-Яа-я0-9._%+-]+(?:\\.[A-Za-zА-Яа-я0-9._%+-]+)*@[A-Za-zА-Яа-я0-9.-]+\\.[A-Za-zА-Яа-я]{2,63}$";
        Pattern EMAIL_PATTERN = Pattern.compile(EMAIL_REGEX);

        if (!EMAIL_PATTERN.matcher(email.strip()).matches()) {
            throw new InvalidEmailException("Некорректный Email");
        }

        repository.save(email, rent);
    }

    public void processPaymentByEmail(String email) throws RentNotFoundException {
        Rent rent = repository.findByEmail(email);
        if (rent == null) {
            throw new RentNotFoundException("Пользователь с email " + email + " не найден в базе данных!");
        }
        double finalPrice = rent.cost();

        rent.setPaid(true);
        repository.save(email, rent);
        paidEmails.add(email.toLowerCase());
        String message = String.format("Счет оплачен. Тариф [%s]. Списано: %.2f руб.",
                rent.getCategory(), finalPrice);
        notificationService.sendNotification(message, email);
    }

    public List<Rent> findVipClients(double minAmount) {
        return repository.findAll().stream()
                .filter(sub -> sub.cost() > minAmount)
                .toList();
    }

    public double calculateTotalRevenue() {
        double total = repository.findAll().stream()
                .mapToDouble(Rent::cost)
                .sum();
        return Math.round(total * 100.0) / 100.0;
    }


    public long countByPlan(String planName) {
        return repository.findAll().stream()
                .filter(sub -> sub.getCategory().equalsIgnoreCase(planName))
                .count();
    }

    public Map<String, List<Rent>> groupSubscriptionsByPlan() {
        return repository.findAll().stream()
                .collect(Collectors.groupingBy(Rent::getCategory));
    }

    public List<Rent> getAllSubscriptions() {
        List<Rent> list = repository.findAll();
        for (Rent sub : list) {
            if (sub.getEmail() != null && paidEmails.contains(sub.getEmail().toLowerCase())) {
                sub.setPaid(true);
            }
        }
        return list;

    }

    public int getTotalSubscriptionsCount() {
        return repository.findAll().size();
    }
}
