/**
 * ESP8266 连接华为云IoTDA示例代码
 * 功能：LED控制 + 温湿度上报
 *
 * 硬件连接：
 * - LED: GPIO2 (D4) - 板载LED
 * - DHT11: GPIO4 (D2) - 可选温湿度传感器
 */

#include <ESP8266WiFi.h>
#include <PubSubClient.h>
#include <ArduinoJson.h>
#include <Ticker.h>

// ==================== WiFi配置 ====================
const char* WIFI_SSID = "你的WiFi名称";
const char* WIFI_PASSWORD = "你的WiFi密码";

// ==================== 华为云IoTDA配置 ====================
// 从华为云控制台获取
const char* MQTT_SERVER = "你的接入地址";  // 例如: xxx.iot-mqtts.cn-north-4.myhuaweicloud.com
const int MQTT_PORT = 1883;                 // MQTT端口

// 设备三元组（注册设备时获得）
const char* DEVICE_ID = "你的设备ID";       // 例如: 6xxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx
const char* DEVICE_SECRET = "你的设备密钥";  // 注册设备时生成的密钥

// ==================== 引脚定义 ====================
#define LED_PIN 2        // GPIO2 (D4) 板载LED，低电平点亮
#define DHT_PIN 4        // GPIO4 (D2) DHT11数据引脚（可选）

// ==================== 全局变量 ====================
WiFiClient espClient;
PubSubClient mqttClient(espClient);
Ticker reportTicker;

// 设备状态
bool ledState = false;
int ledBrightness = 100;
float temperature = 25.0;
float humidity = 60.0;

// MQTT主题
String topicReport;      // 属性上报
String topicCommand;     // 命令下发
String topicCommandResp; // 命令响应
String topicPropertySet; // 属性设置
String topicPropertySetResp; // 属性设置响应

// 标志位
bool needReport = false;

// ==================== 函数声明 ====================
void setupWiFi();
void setupMQTT();
void mqttCallback(char* topic, byte* payload, unsigned int length);
void reconnectMQTT();
void reportProperties();
void handleCommand(String& payload);
void handlePropertySet(String& payload);
void setLedState(bool state);
void setLedBrightness(int brightness);

// ==================== 初始化 ====================
void setup() {
    Serial.begin(115200);
    Serial.println("\n\n========================================");
    Serial.println("ESP8266 华为云IoTDA 智能家居控制器");
    Serial.println("========================================\n");

    // 初始化LED引脚
    pinMode(LED_PIN, OUTPUT);
    digitalWrite(LED_PIN, HIGH);  // 默认关闭（高电平关闭）

    // 构建MQTT主题
    topicReport = String("$oc/devices/") + DEVICE_ID + "/sys/properties/report";
    topicCommand = String("$oc/devices/") + DEVICE_ID + "/sys/commands/#";
    topicCommandResp = String("$oc/devices/") + DEVICE_ID + "/sys/commands/response/request_id=";
    topicPropertySet = String("$oc/devices/") + DEVICE_ID + "/sys/properties/set/#";
    topicPropertySetResp = String("$oc/devices/") + DEVICE_ID + "/sys/properties/set/response/request_id=";

    // 连接WiFi
    setupWiFi();

    // 配置MQTT
    setupMQTT();

    // 定时上报（每30秒）
    reportTicker.attach(30, []() {
        needReport = true;
    });

    Serial.println("\n初始化完成！");
}

// ==================== 主循环 ====================
void loop() {
    // 保持MQTT连接
    if (!mqttClient.connected()) {
        reconnectMQTT();
    }
    mqttClient.loop();

    // 定时上报
    if (needReport) {
        needReport = false;
        reportProperties();
    }

    delay(100);
}

// ==================== WiFi连接 ====================
void setupWiFi() {
    Serial.print("正在连接WiFi: ");
    Serial.println(WIFI_SSID);

    WiFi.mode(WIFI_STA);
    WiFi.begin(WIFI_SSID, WIFI_PASSWORD);

    int attempts = 0;
    while (WiFi.status() != WL_CONNECTED && attempts < 30) {
        delay(500);
        Serial.print(".");
        attempts++;
    }

    if (WiFi.status() == WL_CONNECTED) {
        Serial.println("\n✓ WiFi连接成功！");
        Serial.print("  IP地址: ");
        Serial.println(WiFi.localIP());
    } else {
        Serial.println("\n✗ WiFi连接失败，请检查配置");
        ESP.restart();
    }
}

// ==================== MQTT配置 ====================
void setupMQTT() {
    mqttClient.setServer(MQTT_SERVER, MQTT_PORT);
    mqttClient.setCallback(mqttCallback);
    mqttClient.setBufferSize(1024);  // 增大缓冲区
}

// ==================== MQTT重连 ====================
void reconnectMQTT() {
    while (!mqttClient.connected()) {
        Serial.print("正在连接华为云IoTDA...");

        // 华为云MQTT认证
        // ClientID格式: 设备ID_0_0_时间戳
        String clientId = String(DEVICE_ID) + "_0_0_" + String(millis());

        // 用户名: 设备ID
        // 密码: 设备密钥（简化模式）或HMAC签名（安全模式）

        if (mqttClient.connect(clientId.c_str(), DEVICE_ID, DEVICE_SECRET)) {
            Serial.println(" 成功！");

            // 订阅命令下发主题
            mqttClient.subscribe(topicCommand.c_str());
            Serial.println("✓ 已订阅命令主题");

            // 订阅属性设置主题
            mqttClient.subscribe(topicPropertySet.c_str());
            Serial.println("✓ 已订阅属性设置主题");

            // 连接成功后立即上报一次状态
            reportProperties();

        } else {
            Serial.print(" 失败，错误码=");
            Serial.print(mqttClient.state());
            Serial.println("，5秒后重试...");
            delay(5000);
        }
    }
}

// ==================== MQTT消息回调 ====================
void mqttCallback(char* topic, byte* payload, unsigned int length) {
    String topicStr = String(topic);
    String payloadStr;
    for (unsigned int i = 0; i < length; i++) {
        payloadStr += (char)payload[i];
    }

    Serial.println("\n收到消息:");
    Serial.println("  主题: " + topicStr);
    Serial.println("  内容: " + payloadStr);

    // 处理命令下发
    if (topicStr.indexOf("/sys/commands/") > 0) {
        handleCommand(payloadStr);

        // 提取request_id并响应
        int reqIdStart = topicStr.indexOf("request_id=");
        if (reqIdStart > 0) {
            String requestId = topicStr.substring(reqIdStart + 11);
            String respTopic = topicCommandResp + requestId;
            String respPayload = "{\"result_code\":0,\"response_name\":\"success\"}";
            mqttClient.publish(respTopic.c_str(), respPayload.c_str());
        }
    }

    // 处理属性设置
    if (topicStr.indexOf("/sys/properties/set/") > 0) {
        handlePropertySet(payloadStr);

        // 提取request_id并响应
        int reqIdStart = topicStr.indexOf("request_id=");
        if (reqIdStart > 0) {
            String requestId = topicStr.substring(reqIdStart + 11);
            String respTopic = topicPropertySetResp + requestId;
            String respPayload = "{\"result_code\":0}";
            mqttClient.publish(respTopic.c_str(), respPayload.c_str());
        }
    }
}

// ==================== 处理命令 ====================
void handleCommand(String& payload) {
    StaticJsonDocument<512> doc;
    DeserializationError error = deserializeJson(doc, payload);

    if (error) {
        Serial.println("JSON解析失败");
        return;
    }

    String commandName = doc["command_name"] | "";
    JsonObject paras = doc["paras"];

    Serial.println("  命令名: " + commandName);

    if (commandName == "LED_Control") {
        if (paras.containsKey("switch")) {
            bool state = paras["switch"];
            setLedState(state);
        }
        if (paras.containsKey("brightness")) {
            int brightness = paras["brightness"];
            setLedBrightness(brightness);
        }
        // 命令执行后上报状态
        reportProperties();
    }
}

// ==================== 处理属性设置 ====================
void handlePropertySet(String& payload) {
    StaticJsonDocument<512> doc;
    DeserializationError error = deserializeJson(doc, payload);

    if (error) {
        Serial.println("JSON解析失败");
        return;
    }

    JsonArray services = doc["services"];
    for (JsonObject service : services) {
        String serviceId = service["service_id"] | "";
        JsonObject properties = service["properties"];

        if (serviceId == "LED") {
            if (properties.containsKey("switch")) {
                bool state = properties["switch"];
                setLedState(state);
            }
            if (properties.containsKey("brightness")) {
                int brightness = properties["brightness"];
                setLedBrightness(brightness);
            }
        }
    }

    // 属性设置后上报状态
    reportProperties();
}

// ==================== 上报属性 ====================
void reportProperties() {
    StaticJsonDocument<512> doc;
    JsonArray services = doc.createNestedArray("services");

    // LED服务
    JsonObject ledService = services.createNestedObject();
    ledService["service_id"] = "LED";
    JsonObject ledProps = ledService.createNestedObject("properties");
    ledProps["switch"] = ledState;
    ledProps["brightness"] = ledBrightness;

    // 传感器服务（模拟数据，可接入真实传感器）
    JsonObject sensorService = services.createNestedObject();
    sensorService["service_id"] = "Sensor";
    JsonObject sensorProps = sensorService.createNestedObject("properties");
    sensorProps["temperature"] = temperature + random(-10, 10) / 10.0;  // 模拟波动
    sensorProps["humidity"] = humidity + random(-5, 5);

    String payload;
    serializeJson(doc, payload);

    Serial.println("\n上报属性:");
    Serial.println(payload);

    if (mqttClient.publish(topicReport.c_str(), payload.c_str())) {
        Serial.println("✓ 上报成功");
    } else {
        Serial.println("✗ 上报失败");
    }
}

// ==================== LED控制 ====================
void setLedState(bool state) {
    ledState = state;
    // GPIO2 低电平点亮
    digitalWrite(LED_PIN, state ? LOW : HIGH);
    Serial.println(state ? "→ LED 已开启" : "→ LED 已关闭");
}

void setLedBrightness(int brightness) {
    ledBrightness = constrain(brightness, 0, 100);
    // 如果需要PWM调光，使用analogWrite
    if (ledState) {
        int pwmValue = map(ledBrightness, 0, 100, 1023, 0);  // 反转因为低电平点亮
        analogWrite(LED_PIN, pwmValue);
    }
    Serial.println("→ 亮度设置为: " + String(ledBrightness) + "%");
}
