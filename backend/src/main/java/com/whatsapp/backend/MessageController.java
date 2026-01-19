package com.whatsapp.backend;

import com.whatsapp.backend.service.GeminiService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.HashMap;

@RestController
@RequestMapping("/api")
public class MessageController {

    @Autowired
    private GeminiService geminiService;

    @PostMapping("/message")
    public Map<String, String> receiveMessage(@RequestBody Map<String, Object> payload) {
        String sender = (String) payload.get("sender");
        String message = (String) payload.get("message");
        
        // Extract "isBoss" flag from payload (default: false)
        boolean isBoss = payload.containsKey("isBoss") ? (boolean) payload.get("isBoss") : false;

        System.out.println("📩 Received Message from " + sender + ": " + message + " | Boss Mode: " + isBoss);

        // Process message via Gemini Service
        String aiResponse = geminiService.processMessage(sender, message, isBoss);
        
        Map<String, String> response = new HashMap<>();
        response.put("reply", aiResponse);
        return response;
    }
}