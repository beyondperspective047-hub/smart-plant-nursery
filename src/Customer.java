public class Customer extends Person {
    private String address;

    public Customer(int id, String name, String phone, String address) {
        super(id, name, phone);
        this.address = address;
    }

    @Override public String getRole() { return "Customer"; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
}
