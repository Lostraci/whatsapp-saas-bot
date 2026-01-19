package com.whatsapp.backend.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.whatsapp.backend.model.Appointment;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.*;

import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

@Service
public class SchedulerService {

    private final File DB_FILE = new File("Appointments.json");
    private final ObjectMapper mapper = new ObjectMapper();
    private final String NODE_URL = "http://localhost:3000/send-notification";
    
    // Date Formatter matching the JSON format (YYYY-MM-DD HH:mm)
    private final DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    // Runs every hour at the top of the hour (e.g., 14:00, 15:00)
    @Scheduled(cron = "0 0 * * * *") 
    public void checkUpcomingAppointments() {
        System.out.println("⏰ [Scheduler] Checking for upcoming appointments to send reminders...");

        List<Appointment> appointments = loadAppointments();
        if (appointments == null || appointments.isEmpty()) {
            System.out.println("   -> No appointments found in database.");
            return;
        }

        LocalDateTime now = LocalDateTime.now();

        for (Appointment apt : appointments) {
            try {
                LocalDateTime aptTime = LocalDateTime.parse(apt.dateTime, formatter);
                
                // Calculate difference in minutes
                long minutesUntil = ChronoUnit.MINUTES.between(now, aptTime);

                // Logic: If appointment is between 50 and 70 minutes from now (approx 1 hour)
                if (minutesUntil >= 50 && minutesUntil <= 70) {
                    System.out.println("   -> Sending reminder to: " + apt.name);
                    sendReminder(apt);
                }

            } catch (Exception e) {
                System.err.println("   -> Error parsing date for " + apt.name + ": " + e.getMessage());
            }
        }
    }

    private void sendReminder(Appointment apt) {
        try {
            if (apt.phone == null || apt.phone.length() < 10 || apt.phone.equals("YOK")) {
                System.out.println("   -> Skipped (No valid phone number): " + apt.name);
                return;
            }

            RestTemplate restTemplate = new RestTemplate();
            Map<String, String> body = new HashMap<>();

            // Turkish Reminder Message
            String message = "⏳ Hatırlatma: Sayın " + apt.name + ", randevunuza yaklaşık 1 saat kaldı.\n" +
                             "📅 Tarih: " + apt.dateTime + "\n" +
                             "✂️ İşlem: " + apt.service + "\n" +
                             "📍 Bekliyoruz efendim.";

            String formattedPhone = formatPhoneNumber(apt.phone);
            
            body.put("message", message);
            body.put("phoneNumber", formattedPhone);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<Map<String, String>> entity = new HttpEntity<>(body, headers);

            restTemplate.postForEntity(NODE_URL, entity, String.class);
            System.out.println("   -> ✅ Reminder sent successfully to " + formattedPhone);

        } catch (Exception e) {
            System.err.println("   -> ❌ Failed to send reminder: " + e.getMessage());
        }
    }

    private List<Appointment> loadAppointments() {
        try {
            if (DB_FILE.exists()) {
                return mapper.readValue(DB_FILE, new TypeReference<List<Appointment>>() {});
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
        return null;
    }

    private String formatPhoneNumber(String raw) {
        String clean = raw.replaceAll("[^0-9]", "");
        if (clean.startsWith("0")) clean = clean.substring(1);
        if (clean.length() == 10) clean = "90" + clean;
        return clean + "@c.us";
    }
}