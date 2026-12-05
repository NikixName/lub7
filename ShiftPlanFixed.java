import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public class ShiftPlanFixed {

    static final double MAX_HOURS_PER_SHIFT = 10.0;
    static final String ORDER_FILE_NAME = "наряд.txt";
    static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    static final List<String> log = Collections.synchronizedList(new ArrayList<>());

    public static void main(String[] args) {
        check("характеризующий: три допущенные бригады в исходном порядке",
                "Петров; Козлов; Смирнов; ".equals(
                        make(listOf(
                                new Brigade("Петров", 8.0, true),
                                new Brigade("Козлов", 8.0, true),
                                new Brigade("Смирнов", 7.0, true)
                        ), 3)));

        List<Brigade> withRejects = listOf(
                new Brigade("Иванов", 11.0, true),
                new Brigade("Петров", 0.0, true),
                new Brigade("Сидоров", 4.5, false),
                new Brigade("Козлов", 8.0, true)
        );
        int sizeBefore = withRejects.size();
        check("отсев сверхурочных и недопущенных, состав как у исходной логики",
                "Петров; Козлов; ".equals(make(withRejects, 2)));
        check("исходный список не изменяется во время отбора",
                sizeBefore == withRejects.size()
                        && "Иванов".equals(withRejects.get(0).lastName));

        check("нехватка бригад даёт IllegalArgumentException, а не IndexOutOfBounds",
                throwsIllegalArgument(() -> make(withRejects, 3)));
        check("отрицательная потребность отклоняется осмысленным исключением",
                throwsIllegalArgument(() -> make(withRejects, -1)));
        check("файл наряда записывается в UTF-8 и совпадает с возвращаемой строкой",
                fileMatchesLastOrder("Петров; Козлов; "));

        System.out.println("Журнал: " + log);
        System.out.println("Все самопроверки пройдены.");
    }

    public static String make(List<Brigade> brigades, int need) {
        Objects.requireNonNull(brigades, "список бригад не задан");
        if (need <= 0) {
            throw new IllegalArgumentException("потребность должна быть положительной, получено: " + need);
        }

        List<Brigade> eligible = new ArrayList<>();
        for (Brigade brigade : brigades) {
            Objects.requireNonNull(brigade, "в списке есть пустая бригада");
            if (brigade.hoursPerShift < 0) {
                throw new IllegalArgumentException(
                        "отрицательная продолжительность смены у бригады " + brigade.lastName);
            }
            if (Double.compare(brigade.hoursPerShift, MAX_HOURS_PER_SHIFT) <= 0 && brigade.admitted) {
                eligible.add(brigade);
            }
        }

        if (eligible.size() < need) {
            throw new IllegalArgumentException(
                    "нужно бригад: " + need + ", после отбора доступно: " + eligible.size());
        }

        StringBuilder result = new StringBuilder();
        for (int i = 0; i < need; i++) {
            result.append(eligible.get(i).lastName).append("; ");
        }
        String order = result.toString();

        try (Writer writer = new OutputStreamWriter(
                Files.newOutputStream(Path.of(ORDER_FILE_NAME)), StandardCharsets.UTF_8)) {
            writer.write(order);
        } catch (IOException e) {
            throw new IllegalStateException("не удалось записать файл наряда", e);
        }

        log.add(LocalDate.now().format(DATE_FORMAT) + " наряд сформирован");
        return order;
    }

    static void check(String name, boolean condition) {
        if (condition) {
            System.out.println("[OK] " + name);
        } else {
            System.out.println("[FAIL] " + name);
            throw new AssertionError(name);
        }
    }

    private static List<Brigade> listOf(Brigade... items) {
        List<Brigade> list = new ArrayList<>();
        Collections.addAll(list, items);
        return list;
    }

    private static boolean throwsIllegalArgument(Runnable action) {
        try {
            action.run();
            return false;
        } catch (IllegalArgumentException e) {
            return e.getMessage() != null && !e.getMessage().isBlank();
        }
    }

    private static boolean fileMatchesLastOrder(String expected) {
        try {
            String written = Files.readString(Path.of(ORDER_FILE_NAME), StandardCharsets.UTF_8);
            return expected.equals(written);
        } catch (IOException e) {
            return false;
        }
    }
}

class Brigade {
    final String lastName;
    final double hoursPerShift;
    final boolean admitted;

    Brigade(String lastName, double hoursPerShift, boolean admitted) {
        if (lastName == null || lastName.isBlank()) {
            throw new IllegalArgumentException("фамилия бригады не задана");
        }
        this.lastName = lastName;
        this.hoursPerShift = hoursPerShift;
        this.admitted = admitted;
    }
}
