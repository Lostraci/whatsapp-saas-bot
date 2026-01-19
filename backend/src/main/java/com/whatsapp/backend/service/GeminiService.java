package com.whatsapp.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.*;

import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class GeminiService {

    // TODO: Move API Key to environment variables for security in production
    private final String API_KEY = "*********"; 
    private final String API_URL = "https://api.groq.com/openai/v1/chat/completions";

    @Autowired
    private AppointmentService appointmentService;

    // In-Memory Chat History
    private final Map<String, List<Map<String, String>>> CHAT_HISTORY = new ConcurrentHashMap<>();

    public String processMessage(String senderId, String userMessage, boolean isBoss) {
        try {
            RestTemplate restTemplate = new RestTemplate();
            ObjectMapper mapper = new ObjectMapper();
            String todayDate = LocalDate.now().toString();
            String systemPrompt = "";

            if (isBoss) {
                // --- BOSS MODE (Turkish Prompt) ---
                systemPrompt = 
                    "Sen 'Asistan Burcu'sun. Konuştuğun kişi senin PATRONUN. BUGÜN: " + todayDate + ".\n" +
                    "GÖREVİN: Emirleri uygulamak.\n" +
                    "KURALLAR: Patron 'Ahmet 14' derse detay sorma, kaydet.\n" +
                    "JSON FORMATI:\n" +
                    "- EKLEME: { \"action\": \"ADD\", \"name\": \"İsim\", \"phone\": \"YOK\", \"datetime\": \"YYYY-MM-DD HH:mm\", \"staff\": \"Farketmez\", \"service\": \"Genel\", \"notes\": \"Patron girişi\" }\n" +
                    "- LISTE: { \"action\": \"LIST\" }\n" +
                    "- SOHBET: { \"action\": \"CHAT\", \"response\": \"Tamamdır patron.\" }";
            } else {
                // --- CUSTOMER MODE (Turkish Prompt) ---
                systemPrompt = 
                    "Sen Güzellik Salonu asistanısın. MÜŞTERİ ile konuşuyorsun. BUGÜN: " + todayDate + ".\n" +
                    "TONUN: Kibar ve profesyonel.\n\n" +
                    "⚠️ KRİTİK KURALLAR:\n" +
                    "1. EKSİK BİLGİ VARSA ASLA 'ADD' YAPMA! (Tarih, İsim, İşlem şart).\n" +
                    "2. İSİM YOKSA: { \"action\": \"CHAT\", \"response\": \"İsminizi öğrenebilir miyim?\" } dön.\n" +
                    "3. SAAT YOKSA: { \"action\": \"CHAT\", \"response\": \"Hangi gün ve saat istersiniz?\" } dön.\n" +
                    "JSON FORMATLARI:\n" +
                    "- EKLEME: { \"action\": \"ADD\", \"name\": \"İsim\", \"phone\": \"Müşteri No\", \"datetime\": \"YYYY-MM-DD HH:mm\", \"staff\": \"Personel\", \"service\": \"Hizmet\", \"notes\": \"\" }\n" +
                    "- LISTE: { \"action\": \"LIST\" }\n" +
                    "- SOHBET: { \"action\": \"CHAT\", \"response\": \"Cevabın\" }";
            }

            // Manage Chat History
            List<Map<String, String>> userHistory = CHAT_HISTORY.getOrDefault(senderId, new ArrayList<>());
            Map<String, String> newMessage = new HashMap<>();
            newMessage.put("role", "user");
            newMessage.put("content", userMessage);
            userHistory.add(newMessage);
            
            // Keep only last 10 messages to save context window
            if (userHistory.size() > 10) userHistory.subList(0, userHistory.size() - 10).clear();

            // Prepare API Request
            ObjectNode requestBody = mapper.createObjectNode();
            requestBody.put("model", "llama-3.3-70b-versatile");
            requestBody.put("response_format", mapper.createObjectNode().put("type", "json_object")); 
            ArrayNode messagesArray = mapper.createArrayNode();
            messagesArray.add(mapper.createObjectNode().put("role", "system").put("content", systemPrompt));
            for (Map<String, String> msg : userHistory) {
                messagesArray.add(mapper.createObjectNode().put("role", msg.get("role")).put("content", msg.get("content")));
            }
            requestBody.set("messages", messagesArray);

            // Send Request
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("Authorization", "Bearer " + API_KEY);
            HttpEntity<String> entity = new HttpEntity<>(requestBody.toString(), headers);
            ResponseEntity<String> response = restTemplate.postForEntity(API_URL, entity, String.class);

            // Parse Response
            JsonNode root = mapper.readTree(response.getBody());
            String rawContent = root.path("choices").get(0).path("message").path("content").asText();
            
            // Save Assistant Reply
            Map<String, String> botMsg = new HashMap<>();
            botMsg.put("role", "assistant");
            botMsg.put("content", rawContent);
            userHistory.add(botMsg);
            CHAT_HISTORY.put(senderId, userHistory);

            // Execute Action
            JsonNode botAction = mapper.readTree(rawContent);
            String actionType = botAction.path("action").asText();
            String finalReply = "";

            if (actionType.equals("ADD")) {
                String name = botAction.has("name") ? botAction.path("name").asText() : "";
                String dt = botAction.path("datetime").asText();

                // --- VALIDATION LAYER ---
                // 1. Name Check (If customer didn't provide name)
                if (!isBoss && (name.isEmpty() || name.equalsIgnoreCase("YOK") || name.equalsIgnoreCase("Müşteri"))) {
                    finalReply = "Hitap edebilmem için isminizi öğrenebilir miyim?";
                }
                // 2. Time Check (If AI hallucinated 00:00)
                else if (!isBoss && dt.endsWith("00:00")) {
                    finalReply = "Tarihi anladım ancak saati belirtmediniz. Saat kaçta olsun?";
                } 
                else {
                    // All good, add appointment
                    String phone = botAction.has("phone") ? botAction.path("phone").asText() : senderId;
                    String staff = botAction.has("staff") ? botAction.path("staff").asText() : "Farketmez";
                    String service = botAction.has("service") ? botAction.path("service").asText() : "Genel İşlem";
                    String notes = botAction.has("notes") ? botAction.path("notes").asText() : "";
                    
                    finalReply = appointmentService.addAppointment(name, phone, dt, staff, service, notes);
                }
            } 
            else if (actionType.equals("DELETE")) {
                finalReply = appointmentService.deleteAppointment(botAction.path("name").asText());
            }
            else if (actionType.equals("LIST")) {
                finalReply = appointmentService.getAppointments();
            } 
            else {
                finalReply = botAction.path("response").asText();
            }

            return finalReply;

        } catch (Exception e) {
            e.printStackTrace();
            return "System Error: " + e.getMessage();
        }
    }
}