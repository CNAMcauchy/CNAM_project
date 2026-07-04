package fr.roc.cnam.bluetooth;
public class DeviceModel {
    private String name;
    private String address;

    public DeviceModel(String name, String address) {
        this.name = name;
        this.address = address;
    }
    public String getName() { return name; }
    public String getAddress() { return address; }
}
