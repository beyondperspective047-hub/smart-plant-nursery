import java.util.*;

/** Keeps all plants. */
public class Inventory {
    private final List<Plant> plants = new ArrayList<>();

    public void add(Plant plant) { plants.add(plant); }
    public void delete(int id) { plants.removeIf(p -> p.getId() == id); }
    public List<Plant> getAll() { return plants; }

    public Plant find(int id) {
        for (Plant p : plants) if (p.getId() == id) return p;
        return null;
    }

    public void replace(Plant updated) {
        for (int i = 0; i < plants.size(); i++) {
            if (plants.get(i).getId() == updated.getId()) plants.set(i, updated);
        }
    }

    public List<Plant> search(String text, String type) {
        String q = text.toLowerCase();
        List<Plant> result = new ArrayList<>();
        for (Plant p : plants) {
            boolean textMatch = p.getName().toLowerCase().contains(q) || p.getExtra().toLowerCase().contains(q);
            boolean typeMatch = type.isEmpty() || p.getType().equals(type);
            if (textMatch && typeMatch) result.add(p);
        }
        return result;
    }

    public List<Plant> getLowStock() {
        List<Plant> result = new ArrayList<>();
        for (Plant p : plants) if (p.isLowStock()) result.add(p);
        return result;
    }

    public int getTotalStock() {
        int total = 0;
        for (Plant p : plants) total += p.getStock();
        return total;
    }

    public int nextId() {
        int max = 0;
        for (Plant p : plants) max = Math.max(max, p.getId());
        return max + 1;
    }
}
