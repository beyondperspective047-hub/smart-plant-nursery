import java.util.*;

/** Smart watering: tells which plant needs water or fertilizer. */
public class WateringSchedule {
    public static List<CareTask> allTasks(List<Plant> plants) {
        List<CareTask> tasks = new ArrayList<>();
        for (Plant p : plants) {
            tasks.add(new CareTask(p, true, p.nextWatering()));
            tasks.add(new CareTask(p, false, p.nextFertilizing()));
        }
        tasks.sort(Comparator.comparing(CareTask::getDueDate));
        return tasks;
    }

    public static List<CareTask> dueToday(List<Plant> plants) {
        List<CareTask> due = new ArrayList<>();
        for (CareTask t : allTasks(plants)) if (t.isDue()) due.add(t);
        return due;
    }
}
