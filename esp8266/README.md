# ESP8266 华为云IoTDA 连接指南

## 硬件准备

| 硬件 | 说明 |
|------|------|
| ESP8266 | NodeMCU/Wemos D1 Mini 等 |
| LED | 可使用板载LED (GPIO2) |
| DHT11 | 温湿度传感器（可选） |

### 引脚连接

```
ESP8266          外设
--------         ----
GPIO2 (D4)  -->  LED（板载LED可直接使用）
GPIO4 (D2)  -->  DHT11 DATA引脚（可选）
3.3V        -->  DHT11 VCC
GND         -->  DHT11 GND
```

## 软件准备

### 方式1：Arduino IDE

1. 安装 [Arduino IDE](https://www.arduino.cc/en/software)

2. 添加ESP8266开发板
   - 文件 → 首选项 → 附加开发板管理器网址
   - 添加：`http://arduino.esp8266.com/stable/package_esp8266com_index.json`
   - 工具 → 开发板管理器 → 搜索ESP8266 → 安装

3. 安装依赖库（工具 → 管理库）
   - **PubSubClient** (by Nick O'Leary)
   - **ArduinoJson** (by Benoit Blanchon)

4. 选择开发板
   - 工具 → 开发板 → ESP8266 → NodeMCU 1.0

### 方式2：PlatformIO (推荐)

1. 安装 [VS Code](https://code.visualstudio.com/)
2. 安装 PlatformIO 插件
3. 打开 `esp8266` 文件夹
4. PlatformIO 会自动安装依赖

## 配置步骤

### 1. 修改WiFi配置

```cpp
const char* WIFI_SSID = "你的WiFi名称";
const char* WIFI_PASSWORD = "你的WiFi密码";
```

### 2. 修改华为云配置

```cpp
// MQTT服务器地址（从华为云控制台获取）
const char* MQTT_SERVER = "xxx.iot-mqtts.cn-north-4.myhuaweicloud.com";

// 设备ID（注册设备时生成）
const char* DEVICE_ID = "6xxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx";

// 设备密钥（注册设备时生成）
const char* DEVICE_SECRET = "xxxxxxxxxxxx";
```

### 3. 获取MQTT接入地址

在华为云IoTDA控制台：
1. 进入 **总览** 页面
2. 找到 **接入信息** 区域
3. 复制 **MQTT协议接入地址**

格式示例：
```
xxx.iot-mqtts.cn-north-4.myhuaweicloud.com
```

### 4. 注册设备获取ID和密钥

1. IoTDA控制台 → 设备 → 所有设备
2. 点击 **注册设备**
3. 选择产品，填写设备标识
4. 记录生成的 **设备ID** 和 **设备密钥**

## 上传代码

1. 连接ESP8266到电脑
2. 选择正确的串口
3. 点击上传

## 验证连接

打开串口监视器（波特率115200），正常输出：

```
========================================
ESP8266 华为云IoTDA 智能家居控制器
========================================

正在连接WiFi: YourWiFi
.....
✓ WiFi连接成功！
  IP地址: 192.168.1.100
正在连接华为云IoTDA... 成功！
✓ 已订阅命令主题
✓ 已订阅属性设置主题

上报属性:
{"services":[{"service_id":"LED","properties":{"switch":false,"brightness":100}},{"service_id":"Sensor","properties":{"temperature":25.3,"humidity":58}}]}
✓ 上报成功
```

## 华为云控制台验证

1. 进入 IoTDA控制台 → 设备
2. 查看设备状态是否显示 **在线**
3. 点击设备 → 查看上报的属性数据

## 通过App控制

当ESP8266连接成功后：
1. 打开Android App
2. 设备列表会显示你的设备
3. 点击设备进入控制页面
4. 点击开关按钮，ESP8266的LED会亮灭

## 数据流向

```
┌─────────┐      ┌──────────────┐      ┌─────────┐
│   App   │ ──── │  华为云IoTDA  │ ──── │ ESP8266 │
└─────────┘      └──────────────┘      └─────────┘
                        │
     App发送控制命令 ────┘
                        │
     华为云转发到设备 ──┘
                        │
     ESP8266执行并上报 ─┘
```

## 常见问题

### Q: WiFi连接失败
- 检查WiFi名称和密码
- 确保WiFi是2.4GHz（ESP8266不支持5GHz）

### Q: MQTT连接失败
- 检查MQTT服务器地址是否正确
- 检查设备ID和密钥是否匹配
- 查看华为云控制台设备是否已注册

### Q: 设备显示离线
- 检查ESP8266是否正常运行
- 查看串口输出是否有错误
- 确认网络是否正常

### Q: App收不到数据
- 确认ESP8266已成功上报
- 检查App中的项目ID是否与设备所在项目一致
- 刷新App设备列表

## 扩展功能

### 添加真实温湿度传感器

```cpp
#include <DHT.h>
#define DHT_PIN 4
#define DHT_TYPE DHT11
DHT dht(DHT_PIN, DHT_TYPE);

void setup() {
    dht.begin();
}

void readSensor() {
    temperature = dht.readTemperature();
    humidity = dht.readHumidity();
}
```

### 添加更多LED

修改引脚定义，复制控制逻辑即可扩展。
