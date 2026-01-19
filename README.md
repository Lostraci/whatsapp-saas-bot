# WhatsApp SaaS Bot (Java Spring Boot + Node.js)

This project is a sophisticated **WhatsApp Automation Tool** designed with a microservices-like architecture. It combines the flexibility of **Node.js** for WhatsApp connectivity with the robustness of **Java Spring Boot** for business logic, AI processing (Google Gemini), and appointment management.

## 🚀 Architecture

The system consists of two main components:

1.  **Gateway (Node.js):**
    * Acts as the interface with WhatsApp Web using `whatsapp-web.js`.
    * Listens for incoming messages via WebSocket/Puppeteer.
    * Forwards messages to the Java Backend via HTTP POST.
    * Receives replies from the Backend and sends them to the user.
    * **Port:** 3000

2.  **Backend (Java Spring Boot):**
    * Processes business logic.
    * Integrates with **Google Gemini AI** for intelligent responses.
    * Manages appointment scheduling and database logic.
    * **Port:** 8080

---

## 🛠️ Prerequisites

* **Node.js** (v18 or higher)
* **Java JDK** (17 or 21)
* **Maven** (for building the backend)
* **Google Gemini API Key**

---

## ⚙️ Installation & Setup

### 1. Backend Setup (Java)

1.  Navigate to the `backend` folder.
2.  Open `src/main/resources/application.properties`.
3.  Add your Google Gemini API Key:
    ```properties
    gemini.api.key=YOUR_ACTUAL_API_KEY_HERE
    ```
4.  Build and run the application:
    ```bash
    mvn spring-boot:run
    ```
    *The backend will start on `http://localhost:8080`.*

### 2. Gateway Setup (Node.js)

1.  Navigate to the `gateway` folder.
2.  Install dependencies:
    ```bash
    npm install
    ```
3.  **Configuration:** Open `index.js` and configure the allowed phone numbers:
    ```javascript
    const OWNER_NUMBER = '90533xxxxxxx@c.us'; 
    const CLIENT_NUMBER = '90533xxxxxxx@c.us';
    ```
4.  Start the gateway:
    ```bash
    node index.js
    ```
5.  Scan the **QR Code** that appears in the terminal (or popup window) using your WhatsApp mobile app.

---

## 🐛 Troubleshooting

* **"MarkedUnread" Error:** The Gateway uses a specific `webVersionCache` configuration in `index.js` to lock the WhatsApp Web version. Do not remove this configuration, as newer WhatsApp versions may break compatibility with the library.
* **Connection Issues:** Ensure both the Backend (Port 8080) and Gateway (Port 3000) are running simultaneously.

---

## 📝 Usage

1.  Send a message to the bot from an allowed number.
2.  The Gateway receives the message -> Sends to Java Backend.
3.  Java Backend processes the text using Gemini AI -> Returns a response.
4.  The Gateway replies on WhatsApp.

---

## ⚖️ Disclaimer

This project is not affiliated, associated, authorized, endorsed by, or in any way officially connected with WhatsApp or any of its subsidiaries or its affiliates. The official WhatsApp website can be found at https://whatsapp.com.