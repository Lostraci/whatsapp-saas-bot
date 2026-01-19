package com.whatsapp.backend.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.whatsapp.backend.model.Appointment;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.*;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class AppointmentService {

    private final File DB_FILE = new File("randevular.json");
    private final ObjectMapper mapper = new ObjectMapper();
    private List<Appointment> appointments = new ArrayList<>();
    
    // Node.js Gateway URL
    private final String NODE_URL = "http://localhost:3000/send-notification";
    
    // --- CONFIGURATION ---
    // Update this with the real Admin number or load from properties
    private final String ADMIN_PHONE = "90*********@c.us"; 

    // Shop Capacity (Max parallel appointments)
    private final int SHOP_CAPACITY = 3; 

    public AppointmentService() {
        loadData();
    }

    /**
     * Adds a new appointment with capacity and staff availability checks.
     */
    public String addAppointment(String name, String phone, String dateTime, String staff, String service, String notes) {
        
        // 1. Check Shop Capacity
        long countInSlot = appointments.stream()
                .filter(a -> a.dateTime.equals(dateTime))
                .count();

        if (countInSlot >= SHOP_CAPACITY) {
            return "❌ O saat (" + dateTime + ") tamamen dolu patron! Dükkan kapasitesi doldu.";
        }

        // 2. Check Staff Availability (if specific staff requested)
        if (!staff.equalsIgnoreCase("Farketmez")) {
            boolean staffBusy = appointments.stream()
                    .anyMatch(a -> a.dateTime.equals(dateTime) && a.staff.equalsIgnoreCase(staff));
            
            if (staffBusy) {
                return "❌ " + staff + " o saatte başka müşteriye bakıyor.";
            }
        }

        // 3. Save Appointment
        Appointment newApt = new Appointment(name, phone, dateTime, staff, service, notes);
        appointments.add(newApt);
        // Sort by date
        appointments.sort(Comparator.comparing(a -> a.dateTime));
        saveData();

        // --- NOTIFICATIONS ---

        // A. Send Confirmation to Customer (Turkish)
        if (phone != null && phone.length() > 9 && !phone.equals("YOK")) {
            String customerMsg = "✅ Randevunuz Oluşturuldu!\n" +
                                 "📅 Tarih: " + dateTime + "\n" +
                                 "✂️ İşlem: " + service + "\n" +
                                 "📍 Bekliyoruz efendim.";
            sendToWhatsApp(phone, customerMsg);
        }

        // B. Send Notification to Boss (Turkish)
        String adminMsg = "🔔 **YENİ İŞ GELDİ PATRON!**\n" +
                          "👤 Müşteri: " + name + " (" + phone + ")\n" +
                          "📅 Tarih: " + dateTime + "\n" +
                          "✂️ İşlem: " + service + " (" + staff + ")";
        sendToWhatsApp(ADMIN_PHONE, adminMsg);

        return "İşlem başarıyla tamamlandı. Bilgilendirme mesajları gönderildi.";
    }

    public String deleteAppointment(String name) {
        boolean removed = appointments.removeIf(apt -> apt.name.toLowerCase().contains(name.toLowerCase()));
        if (removed) {
            saveData();
            return "🗑️ " + name + " randevusu iptal edildi.";
        }
        return "❌ Kayıt bulunamadı.";
    }

    public String getAppointments() {
        if (appointments.isEmpty()) return "📂 Randevu defteri şu an boş.";
        
        StringBuilder sb = new StringBuilder("📅 **GÜNCEL DURUM:**\n");
        for (Appointment apt : appointments) {
            sb.append("🕒 " + apt.dateTime + " | " + apt.name + " (" + apt.service + ")\n");
        }
        return sb.toString();
    }

    // --- HELPER METHODS ---

    private void sendToWhatsApp(String targetPhone, String message) {
        try {
            RestTemplate restTemplate = new RestTemplate();
            Map<String, String> body = new HashMap<>();
            
            // Format phone number to international format (e.g., 90532...)
            String clean = targetPhone.replaceAll("[^0-9]", "");
            if (clean.startsWith("0")) clean = clean.substring(1);
            if (clean.length() == 10) clean = "90" + clean;
            String formattedPhone = clean + "@c.us";

            body.put("message", message);
            body.put("phoneNumber", formattedPhone);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<Map<String, String>> entity = new HttpEntity<>(body, headers);

            restTemplate.postForEntity(NODE_URL, entity, String.class);
            System.out.println("✅ Notification sent to: " + formattedPhone);

        } catch (Exception e) {
            System.out.println("⚠️ Failed to send WhatsApp message: " + e.getMessage());
        }
    }

    private void saveData() {
        try { mapper.writeValue(DB_FILE, appointments); } catch (IOException e) { e.printStackTrace(); }
    }

    private void loadData() {
        try {
            if (DB_FILE.exists()) appointments = mapper.readValue(DB_FILE, new TypeReference<List<Appointment>>() {});
        } catch (IOException e) { e.printStackTrace(); }
    }
}