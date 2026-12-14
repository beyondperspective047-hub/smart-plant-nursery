import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** One watering or fertilizing job. */
public class CareTask {
    private final Plant plant;
    private final boolean water;      // true = water, false = fertilize
    private final LocalDate dueDate;

    public CareTask(Plant plant, boolean water, LocalDate dueDate) {
        this.plant = plant;
        this.water = water;
        this.dueDate = dueDate;
    }

    public Plant getPlant() { return plant; }
    public boolean isWater() { return water; }
    public LocalDate getDueDate() { return dueDate; }
    public long daysLeft() { return ChronoUnit.DAYS.between(LocalDate.now(), dueDate); }
    public boolean isDue() { return daysLeft() <= 0; }
}
