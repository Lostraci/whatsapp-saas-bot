const { Client, LocalAuth } = require('whatsapp-web.js');
const qrcode = require('qrcode-terminal');
const axios = require('axios');
const express = require('express');
const bodyParser = require('body-parser');

// --- CONFIGURATION ---
const JAVA_BACKEND_URL = 'http://localhost:8080/api/message';
const APP_PORT = 3000; 

// --- PHONE NUMBERS (Format: 90533...@c.us) ---
const OWNER_NUMBER = '905331486773@c.us'; 
const CLIENT_NUMBER = '905336578004@c.us'; 
const ALLOWED_NUMBERS = [ OWNER_NUMBER, CLIENT_NUMBER ];

const client = new Client({
    authStrategy: new LocalAuth(),
    // 🔥 CRITICAL: Lock WhatsApp Web version to a stable release to prevent errors
    webVersionCache: {
        type: "remote",
        remotePath: "https://raw.githubusercontent.com/wppconnect-team/wa-version/main/html/2.2412.54.html",
    },
    puppeteer: {
        headless: false, // Set to true for production (no UI)
        args: [
            '--no-sandbox',
            '--disable-setuid-sandbox',
            '--disable-dev-shm-usage',
            '--disable-accelerated-2d-canvas',
            '--no-first-run',
            '--no-zygote',
            '--disable-gpu'
        ]
    }
});

const app = express();
app.use(bodyParser.json());

// 1. QR CODE EVENT
client.on('qr', (qr) => {
    console.log('📱 QR Code received! Scan it with your phone.');
    qrcode.generate(qr, { small: true });
});

// 2. READY EVENT
client.on('ready', () => {
    console.log('✅ SYSTEM READY! WhatsApp Client is connected.');
    app.listen(APP_PORT, () => {
        console.log(`👂 Gateway listening on port ${APP_PORT}...`);
    });
});

// 3. INCOMING MESSAGE HANDLING
client.on('message_create', async msg => {
    // Ignore own messages, status updates, and broadcasts
    if (msg.fromMe || msg.isStatus || msg.type === 'broadcast') return;

    // Check allowlist
    if (!ALLOWED_NUMBERS.includes(msg.from)) return;

    const isOwner = (msg.from === OWNER_NUMBER);
    console.log(`📩 New Message: "${msg.body}" | From: ${isOwner ? '👑 OWNER' : '👤 CLIENT'}`);

    try {
        // Forward to Java Backend
        const response = await axios.post(JAVA_BACKEND_URL, {
            sender: msg.from,
            message: msg.body,
            isBoss: isOwner
        });

        // Send Reply if Backend provides one
        if (response.data && response.data.reply) {
            // Safety delay to prevent spam detection
            await new Promise(r => setTimeout(r, 1000));
            await client.sendMessage(msg.from, response.data.reply);
        }
    } catch (error) {
        console.error('❌ ERROR:', error.message);
    }
});

// Start Client
client.initialize();