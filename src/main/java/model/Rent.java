package model;

import exception.InvalidRentException;
import exception.SleepingBagisTakenException;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.SuperBuilder;

import java.util.ArrayList;
import java.util.List;


@Getter
@ToString
@SuperBuilder
public abstract class Rent {
    private final String owner;
    private final double price;
    private final String Category;
    private String phone;
    @Setter
    private String email;
    private boolean paid = false;

    @Builder.Default
    private final List<SleepingBag> isSleepingBag = new ArrayList<>();

    // Старый конструктор (для совместимости с тестами и старым кодом)
    public Rent(String name, double price, String category) {
        this(name, price, category, null);
    }

    // Новый конструктор с телефоном
    public Rent(String name, double price, String category, String phone) {
        this.owner = name;
        if (price <= 0.0) {
            throw new InvalidRentException("Цена не может быть равна 0 или быть меньше 0");
        }
        this.price = price;
        this.Category = category;
        this.phone = phone;
        this.isSleepingBag = new ArrayList<>();
    }

    public void addBag(SleepingBag b) {
        if (b == null) throw new IllegalArgumentException("Нельзя добавить пустую опцию (null)!");
        if (b.isTaken()) throw new SleepingBagisTakenException("Нельзя добавить спальный мешок, который уже занят");
        this.isSleepingBag.add(b);
        b.setTaken(true);
    }

    public void addBag(SleepingBag b, boolean warm) {
        if (b == null) throw new IllegalArgumentException("Нельзя добавить пустую опцию (null)!");
        if (b.isTaken()) throw new SleepingBagisTakenException("Нельзя добавить спальный мешок, который уже занят");
        this.isSleepingBag.add(b);
        b.setPrice(b.getPrice() * 1.5);
        b.setTaken(true);
    }

    // Вспомогательный метод для подсчета суммы всех опций через Stream API
    protected double calculateOptionsTotal() {
        return isSleepingBag.stream()
                .mapToDouble(SleepingBag::getPrice)
                .sum();
    }

    public abstract double cost();

    public double getKoficient() {
        return switch (getCategory()) {
            case "Medium" -> 1.6;
            case "Large" -> 2.30;
            default -> 1.0;
        };
    }
    public void setPaid(boolean b){
        this.paid=b;
    }

    public boolean getPaid(){
        return paid;
    }

    public String getPhone() { return phone;}

    public void setPhone(String b){
        this.phone=b;
    }

}