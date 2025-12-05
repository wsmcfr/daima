/**
 * ESP8266 + STM32 华为云IoTDA 通信桥接
 *
 * 功能：
 * 1. 接收STM32串口数据 → 上报华为云
 * 2. 接收华为云命令 → 转发给STM32
 *
 * 串口分配：
 * - Serial (GPIO1/3): 调试输出
 * - SoftwareSerial (GPIO4/5): 与STM32通信
 *
 * 通信协议（与STM32约定）：
 * - 帧头: 0xAA 0x55
 * - 长度: 1字节
 * - 命令: 1字节
 * - 数据: N字节
 * - 校验: 1字节（异或校验）
 * - 帧尾: 0x0D 0x0A
 */

#include <ESP8266WiFi.h>
#include <PubSubClient.h>
#include <ArduinoJson.h>
#include <SoftwareSerial.h>
#include <Ticker.h>

// ==================== WiFi配置 ====================
const char* WIFI_SSID = "你的WiFi名称";
const char* WIFI_PASSWORD = "你的WiFi密码";

// ==================== 华为云IoTDA配置 ====================
const char* MQTT_SERVER = "你的接入地址";  // 例如: xxx.iot-mqtts.cn-north-4.myhuaweicloud.com
const int MQTT_PORT = 1883;

const char* DEVICE_ID = "你的设备ID";
const char* DEVICE_SECRET = "你的设备密钥";

// ==================== 串口引脚定义 ====================
// ESP8266 与 STM32 通信
#define STM32_RX_PIN  4   // D2 - 接STM32的TX
#define STM32_TX_PIN  5   // D1 - 接STM32的RX

SoftwareSerial stm32Serial(STM32_RX_PIN, STM32_TX_PIN);

// ==================== 通信协议定义 ====================
// 帧格式: AA 55 LEN CMD DATA... CHK 0D 0A

#define FRAME_HEAD_1    0xAA
#define FRAME_HEAD_2    0x55
#define FRAME_TAIL_1    0x0D
#define FRAME_TAIL_2    0x0A

// 命令定义 (STM32 → ESP8266 上报)
#define CMD_REPORT_LED_STATUS    0x01  // 上报LED状态
#define CMD_REPORT_SENSOR_DATA   0x02  // 上报传感器数据
#define CMD_REPORT_DEVICE_STATUS 0x03  // 上报设备状态
#define CMD_HEARTBEAT            0x04  // 心跳包

// 命令定义 (ESP8266 → STM32 控制)
#define CMD_SET_LED              0x81  // 设置LED
#define CMD_SET_BRIGHTNESS       0x82  // 设置亮度
#define CMD_SET_FAN              0x83  // 设置风扇
#define CMD_SET_MOTOR            0x84  // 设置电机
#define CMD_QUERY_STATUS         0x85  // 查询状态

// ==================== 全局变量 ====================
WiFiClient espClient;
PubSubClient mqttClient(espClient);
Ticker heartbeatTicker;

// MQTT主题
String topicReport;
String topicCommand;
String topicCommandResp;
String topicPropertySet;
String topicPropertySetResp;

// 设备状态缓存（从STM32接收）
struct DeviceStatus {
    bool ledOn = false;
    uint8_t ledBrightness = 100;
    float temperature = 0;
    float humidity = 0;
    uint16_t lightLevel = 0;
    bool fanOn = false;
    bool motionDetected = false;
    uint32_t lastUpdate = 0;
} deviceStatus;

// 串口接收缓冲
#define RX_BUFFER_SIZE 64
uint8_t rxBuffer[RX_BUFFER_SIZE];
uint8_t rxIndex = 0;
uint8_t rxState = 0;  // 状态机
uint8_t rxLength = 0;

// ==================== 函数声明 ====================
void setupWiFi();
void setupMQTT();
void reconnectMQTT();
void mqttCallback(char* topic, byte* payload, unsigned int length);
void processStm32Data();
void parseStm32Frame(uint8_t* data, uint8_t len);
void sendToStm32(uint8_t cmd, uint8_t* data, uint8_t len);
void reportToCloud();
void handleCloudCommand(String& payload);
void handlePropertySet(String& payload);
uint8_t calcChecksum(uint8_t* data, uint8_t len);

// ==================== 初始化 ====================
void setup() {
    // 调试串口
    Serial.begin(115200);
    Serial.println("\n\n========================================");
    Serial.println("ESP8266-STM32 华为云IoTDA 网关");
    Serial.println("========================================\n");

    // STM32通信串口
    stm32Serial.begin(9600);
    Serial.println("✓ STM32串口初始化完成 (9600bps)");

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

    // 心跳定时器（每10秒向STM32发送心跳）
    heartbeatTicker.attach(10, []() {
        sendToStm32(CMD_QUERY_STATUS, NULL, 0);
    });

    Serial.println("\n✓ 初始化完成，等待STM32数据...\n");
}

// ==================== 主循环 ====================
void loop() {
    // 保持MQTT连接
    if (!mqttClient.connected()) {
        reconnectMQTT();
    }
    mqttClient.loop();

    // 处理STM32串口数据
    processStm32Data();

    delay(10);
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
        Serial.println("\n✗ WiFi连接失败");
        ESP.restart();
    }
}

// ==================== MQTT配置 ====================
void setupMQTT() {
    mqttClient.setServer(MQTT_SERVER, MQTT_PORT);
    mqttClient.setCallback(mqttCallback);
    mqttClient.setBufferSize(1024);
}

void reconnectMQTT() {
    while (!mqttClient.connected()) {
        Serial.print("连接华为云...");

        String clientId = String(DEVICE_ID) + "_0_0_" + String(millis());

        if (mqttClient.connect(clientId.c_str(), DEVICE_ID, DEVICE_SECRET)) {
            Serial.println(" 成功！");
            mqttClient.subscribe(topicCommand.c_str());
            mqttClient.subscribe(topicPropertySet.c_str());
            Serial.println("✓ 已订阅云端主题");
        } else {
            Serial.print(" 失败(");
            Serial.print(mqttClient.state());
            Serial.println(")，5秒后重试");
            delay(5000);
        }
    }
}

// ==================== MQTT回调 ====================
void mqttCallback(char* topic, byte* payload, unsigned int length) {
    String topicStr = String(topic);
    String payloadStr;
    for (unsigned int i = 0; i < length; i++) {
        payloadStr += (char)payload[i];
    }

    Serial.println("\n[云端] 收到消息:");
    Serial.println("  主题: " + topicStr);
    Serial.println("  内容: " + payloadStr);

    // 处理命令
    if (topicStr.indexOf("/sys/commands/") > 0) {
        handleCloudCommand(payloadStr);

        // 响应
        int reqIdStart = topicStr.indexOf("request_id=");
        if (reqIdStart > 0) {
            String requestId = topicStr.substring(reqIdStart + 11);
            String respTopic = topicCommandResp + requestId;
            mqttClient.publish(respTopic.c_str(), "{\"result_code\":0}");
        }
    }

    // 处理属性设置
    if (topicStr.indexOf("/sys/properties/set/") > 0) {
        handlePropertySet(payloadStr);

        int reqIdStart = topicStr.indexOf("request_id=");
        if (reqIdStart > 0) {
            String requestId = topicStr.substring(reqIdStart + 11);
            String respTopic = topicPropertySetResp + requestId;
            mqttClient.publish(respTopic.c_str(), "{\"result_code\":0}");
        }
    }
}

// ==================== 处理云端命令 → 转发STM32 ====================
void handleCloudCommand(String& payload) {
    StaticJsonDocument<512> doc;
    if (deserializeJson(doc, payload)) return;

    String cmdName = doc["command_name"] | "";
    JsonObject paras = doc["paras"];

    Serial.println("  → 转发命令到STM32: " + cmdName);

    if (cmdName == "LED_Control") {
        uint8_t data[2];
        data[0] = paras["switch"] ? 1 : 0;
        data[1] = paras["brightness"] | 100;
        sendToStm32(CMD_SET_LED, data, 2);
    }
    else if (cmdName == "Fan_Control") {
        uint8_t data[1];
        data[0] = paras["switch"] ? 1 : 0;
        sendToStm32(CMD_SET_FAN, data, 1);
    }
    else if (cmdName == "Motor_Control") {
        uint8_t data[2];
        data[0] = paras["switch"] ? 1 : 0;
        data[1] = paras["speed"] | 50;
        sendToStm32(CMD_SET_MOTOR, data, 2);
    }
}

// ==================== 处理属性设置 → 转发STM32 ====================
void handlePropertySet(String& payload) {
    StaticJsonDocument<512> doc;
    if (deserializeJson(doc, payload)) return;

    JsonArray services = doc["services"];
    for (JsonObject service : services) {
        String serviceId = service["service_id"] | "";
        JsonObject props = service["properties"];

        if (serviceId == "LED") {
            uint8_t data[2];
            data[0] = props["switch"] ? 1 : 0;
            data[1] = props["brightness"] | 100;
            sendToStm32(CMD_SET_LED, data, 2);
            Serial.println("  → LED控制: " + String(data[0]) + ", 亮度: " + String(data[1]));
        }
    }
}

// ==================== 发送数据到STM32 ====================
void sendToStm32(uint8_t cmd, uint8_t* data, uint8_t len) {
    uint8_t frame[RX_BUFFER_SIZE];
    uint8_t idx = 0;

    // 帧头
    frame[idx++] = FRAME_HEAD_1;
    frame[idx++] = FRAME_HEAD_2;

    // 长度（命令+数据）
    frame[idx++] = len + 1;

    // 命令
    frame[idx++] = cmd;

    // 数据
    for (uint8_t i = 0; i < len; i++) {
        frame[idx++] = data[i];
    }

    // 校验（从长度到数据）
    uint8_t chk = calcChecksum(&frame[2], len + 2);
    frame[idx++] = chk;

    // 帧尾
    frame[idx++] = FRAME_TAIL_1;
    frame[idx++] = FRAME_TAIL_2;

    // 发送
    stm32Serial.write(frame, idx);

    Serial.print("[STM32] 发送: ");
    for (uint8_t i = 0; i < idx; i++) {
        Serial.printf("%02X ", frame[i]);
    }
    Serial.println();
}

// ==================== 处理STM32串口数据 ====================
void processStm32Data() {
    while (stm32Serial.available()) {
        uint8_t byte = stm32Serial.read();

        switch (rxState) {
            case 0:  // 等待帧头1
                if (byte == FRAME_HEAD_1) {
                    rxBuffer[0] = byte;
                    rxIndex = 1;
                    rxState = 1;
                }
                break;

            case 1:  // 等待帧头2
                if (byte == FRAME_HEAD_2) {
                    rxBuffer[rxIndex++] = byte;
                    rxState = 2;
                } else {
                    rxState = 0;
                }
                break;

            case 2:  // 接收长度
                rxLength = byte;
                rxBuffer[rxIndex++] = byte;
                if (rxLength > 0 && rxLength < RX_BUFFER_SIZE - 6) {
                    rxState = 3;
                } else {
                    rxState = 0;
                }
                break;

            case 3:  // 接收数据+校验
                rxBuffer[rxIndex++] = byte;
                if (rxIndex >= rxLength + 4) {  // 头2+长1+数据N+校验1
                    rxState = 4;
                }
                break;

            case 4:  // 等待帧尾1
                if (byte == FRAME_TAIL_1) {
                    rxState = 5;
                } else {
                    rxState = 0;
                }
                break;

            case 5:  // 等待帧尾2
                rxState = 0;
                if (byte == FRAME_TAIL_2) {
                    // 校验
                    uint8_t chk = calcChecksum(&rxBuffer[2], rxLength + 1);
                    if (chk == rxBuffer[rxLength + 3]) {
                        // 解析数据
                        parseStm32Frame(&rxBuffer[3], rxLength);
                    } else {
                        Serial.println("[STM32] 校验失败");
                    }
                }
                break;
        }
    }
}

// ==================== 解析STM32数据帧 ====================
void parseStm32Frame(uint8_t* data, uint8_t len) {
    uint8_t cmd = data[0];

    Serial.print("[STM32] 收到命令: 0x");
    Serial.println(cmd, HEX);

    switch (cmd) {
        case CMD_REPORT_LED_STATUS:
            // data[1]=开关, data[2]=亮度
            if (len >= 3) {
                deviceStatus.ledOn = data[1];
                deviceStatus.ledBrightness = data[2];
                deviceStatus.lastUpdate = millis();
                Serial.printf("  LED: %s, 亮度: %d%%\n",
                    deviceStatus.ledOn ? "ON" : "OFF",
                    deviceStatus.ledBrightness);
                reportToCloud();
            }
            break;

        case CMD_REPORT_SENSOR_DATA:
            // data[1-2]=温度*10, data[3-4]=湿度*10, data[5-6]=光照
            if (len >= 7) {
                deviceStatus.temperature = ((data[1] << 8) | data[2]) / 10.0;
                deviceStatus.humidity = ((data[3] << 8) | data[4]) / 10.0;
                deviceStatus.lightLevel = (data[5] << 8) | data[6];
                deviceStatus.lastUpdate = millis();
                Serial.printf("  温度: %.1f°C, 湿度: %.1f%%, 光照: %d\n",
                    deviceStatus.temperature,
                    deviceStatus.humidity,
                    deviceStatus.lightLevel);
                reportToCloud();
            }
            break;

        case CMD_REPORT_DEVICE_STATUS:
            // data[1]=LED, data[2]=亮度, data[3]=风扇, data[4]=人体感应
            if (len >= 5) {
                deviceStatus.ledOn = data[1];
                deviceStatus.ledBrightness = data[2];
                deviceStatus.fanOn = data[3];
                deviceStatus.motionDetected = data[4];
                deviceStatus.lastUpdate = millis();
                reportToCloud();
            }
            break;

        case CMD_HEARTBEAT:
            Serial.println("  STM32心跳正常");
            break;

        default:
            Serial.println("  未知命令");
            break;
    }
}

// ==================== 上报数据到华为云 ====================
void reportToCloud() {
    StaticJsonDocument<512> doc;
    JsonArray services = doc.createNestedArray("services");

    // LED服务
    JsonObject ledService = services.createNestedObject();
    ledService["service_id"] = "LED";
    JsonObject ledProps = ledService.createNestedObject("properties");
    ledProps["switch"] = deviceStatus.ledOn;
    ledProps["brightness"] = deviceStatus.ledBrightness;

    // 传感器服务
    JsonObject sensorService = services.createNestedObject();
    sensorService["service_id"] = "Sensor";
    JsonObject sensorProps = sensorService.createNestedObject("properties");
    sensorProps["temperature"] = deviceStatus.temperature;
    sensorProps["humidity"] = deviceStatus.humidity;
    sensorProps["light"] = deviceStatus.lightLevel;

    // 其他设备服务
    JsonObject deviceService = services.createNestedObject();
    deviceService["service_id"] = "Device";
    JsonObject deviceProps = deviceService.createNestedObject("properties");
    deviceProps["fan"] = deviceStatus.fanOn;
    deviceProps["motion"] = deviceStatus.motionDetected;

    String payload;
    serializeJson(doc, payload);

    Serial.println("\n[云端] 上报数据:");
    Serial.println(payload);

    if (mqttClient.publish(topicReport.c_str(), payload.c_str())) {
        Serial.println("✓ 上报成功");
    } else {
        Serial.println("✗ 上报失败");
    }
}

// ==================== 计算校验和 ====================
uint8_t calcChecksum(uint8_t* data, uint8_t len) {
    uint8_t chk = 0;
    for (uint8_t i = 0; i < len; i++) {
        chk ^= data[i];
    }
    return chk;
}
