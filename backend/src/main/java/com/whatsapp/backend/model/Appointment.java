package com.whatsapp.backend.model;

public class Appointment {
    public String name;       // Customer Name
    public String phone;      // Phone Number
    public String dateTime;   // Date (YYYY-MM-DD HH:mm)
    public String staff;      // Preferred Staff (e.g., John, Any)
    public String service;    // Service Type (e.g., Haircut)
    public String notes;      // Extra Notes

    // Empty constructor is required for Jackson JSON serialization
    public Appointment() {}

    public Appointment(String name, String phone, String dateTime, String staff, String service, String notes) {
        this.name = name;
        this.phone = phone;
        this.dateTime = dateTime;
        this.staff = staff;
        this.service = service;
        this.notes = notes;
    }
}