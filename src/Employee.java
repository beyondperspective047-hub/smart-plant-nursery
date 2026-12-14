public class Employee extends Person {
    private String position;
    private double salary;
    private final boolean coreTeam;   // true = one of the 3 project members who run the nursery

    public Employee(int id, String name, String phone, String position, double salary, boolean coreTeam) {
        super(id, name, phone);
        this.position = position;
        this.salary = salary;
        this.coreTeam = coreTeam;
    }

    public boolean isCoreTeam() { return coreTeam; }

    @Override public String getRole() { return "Employee"; }
    public String getPosition() { return position; }
    public void setPosition(String position) { this.position = position; }
    public double getSalary() { return salary; }
    public void setSalary(double salary) { this.salary = salary; }
}
