# 智能家居物联网系统 - 完整开发文档

> 基于 **华为云IoTDA** + **ESP8266** + **STM32** + **Android App** 的智能家居控制系统

---

## 目录

1. [项目概述](#1-项目概述)
2. [系统架构](#2-系统架构)
3. [硬件清单与连接](#3-硬件清单与连接)
4. [项目文件结构](#4-项目文件结构)
5. [华为云IoTDA配置](#5-华为云iotda配置)
6. [ESP8266开发指南](#6-esp8266开发指南)
7. [STM32开发指南](#7-stm32开发指南)
8. [Android App开发指南](#8-android-app开发指南)
9. [通信协议详解](#9-通信协议详解)
10. [功能说明](#10-功能说明)
11. [部署与测试](#11-部署与测试)
12. [常见问题](#12-常见问题)
13. [扩展开发](#13-扩展开发)

---

## 1. 项目概述

### 1.1 项目简介

本项目是一个完整的智能家居物联网解决方案，实现了从硬件控制到云端通信再到移动端控制的全链路功能。

### 1.2 主要功能

| 功能模块 | 描述 |
|---------|------|
| LED控制 | 远程开关、亮度调节 |
| 传感器数据 | 温湿度、光照等数据采集与展示 |
| 场景联动 | 预设场景一键执行（回家、离家、睡眠等） |
| 设备管理 | 设备列表、状态监控、在线/离线检测 |
| 云端配置 | App内直接配置华为云参数 |

### 1.3 技术栈

| 层级 | 技术选型 |
|------|---------|
| 移动端 | Android (Kotlin + Jetpack Compose + Material Design 3) |
| 云平台 | 华为云 IoTDA (设备接入服务) |
| 网关 | ESP8266 (Arduino/PlatformIO) |
| 主控 | STM32 (HAL库) |
| 通信协议 | MQTT (云端) + 自定义串口协议 (本地) |

---

## 2. 系统架构

### 2.1 整体架构图

```
┌────────────────────────────────────────────────────────────────────────────┐
│                              用户层                                        │
│                                                                            │
│                         ┌─────────────┐                                    │
│                         │  Android    │                                    │
│                         │    App      │                                    │
│                         └──────┬──────┘                                    │
│                                │ REST API                                  │
│                                │ (AK/SK认证)                               │
├────────────────────────────────┼───────────────────────────────────────────┤
│                              云端层                                        │
│                                │                                           │
│                    ┌───────────┴───────────┐                               │
│                    │     华为云 IoTDA      │                               │
│                    │   ┌───────────────┐   │                               │
│                    │   │ 设备管理      │   │                               │
│                    │   │ 消息转发      │   │                               │
│                    │   │ 数据存储      │   │                               │
│                    │   │ 规则引擎      │   │                               │
│                    │   └───────────────┘   │                               │
│                    └───────────┬───────────┘                               │
│                                │ MQTT                                      │
│                                │ (设备密钥认证)                            │
├────────────────────────────────┼───────────────────────────────────────────┤
│                              网关层                                        │
│                                │                                           │
│                    ┌───────────┴───────────┐                               │
│                    │       ESP8266         │                               │
│                    │   ┌───────────────┐   │                               │
│                    │   │ WiFi连接      │   │                               │
│                    │   │ MQTT客户端    │   │                               │
│                    │   │ 协议转换      │   │                               │
│                    │   │ 数据缓存      │   │                               │
│                    │   └───────────────┘   │                               │
│                    └───────────┬───────────┘                               │
│                                │ UART (9600bps)                            │
│                                │ (自定义协议)                              │
├────────────────────────────────┼───────────────────────────────────────────┤
│                              控制层                                        │
│                                │                                           │
│                    ┌───────────┴───────────┐                               │
│                    │        STM32          │                               │
│                    │   ┌───────────────┐   │                               │
│                    │   │ GPIO控制      │   │                               │
│                    │   │ PWM输出       │   │                               │
│                    │   │ ADC采集       │   │                               │
│                    │   │ 传感器驱动    │   │                               │
│                    │   └───────────────┘   │                               │
│                    └───────────┬───────────┘                               │
│                                │                                           │
├────────────────────────────────┼───────────────────────────────────────────┤
│                              设备层                                        │
│                                │                                           │
│              ┌─────────────────┼─────────────────┐                         │
│              │                 │                 │                         │
│        ┌─────┴─────┐    ┌──────┴──────┐   ┌─────┴─────┐                   │
│        │   LED灯   │    │  温湿度传感器 │   │  继电器   │                   │
│        │  (GPIO)   │    │   (DHT11)   │   │  (风扇等) │                   │
│        └───────────┘    └─────────────┘   └───────────┘                   │
│                                                                            │
└────────────────────────────────────────────────────────────────────────────┘
```

### 2.2 数据流向

#### 控制流（下行）
```
App点击"开灯"
    ↓
App调用华为云API: PUT /devices/{id}/properties
    ↓
华为云IoTDA收到属性设置请求
    ↓
华为云通过MQTT推送到ESP8266: $oc/devices/{id}/sys/properties/set/request_id=xxx
    ↓
ESP8266解析JSON，构建串口帧: AA 55 03 81 01 64 E7 0D 0A
    ↓
STM32接收串口数据，解析命令
    ↓
STM32控制GPIO，点亮LED
    ↓
STM32上报状态: AA 55 03 01 01 64 E7 0D 0A
    ↓
ESP8266收到，上报华为云: $oc/devices/{id}/sys/properties/report
    ↓
App刷新，显示LED已开启
```

#### 数据流（上行）
```
STM32读取DHT11温湿度
    ↓
STM32构建数据帧: AA 55 07 02 00 FA 02 58 01 F4 XX 0D 0A
                         (温度25.0°C, 湿度60.0%, 光照500)
    ↓
ESP8266接收并解析
    ↓
ESP8266上报华为云MQTT
    ↓
华为云存储数据
    ↓
App调用API获取设备影子
    ↓
App界面显示: 温度25.0°C, 湿度60.0%
```

---

## 3. 硬件清单与连接

### 3.1 硬件清单

| 序号 | 名称 | 型号 | 数量 | 用途 |
|------|------|------|------|------|
| 1 | 主控芯片 | STM32F103C8T6 | 1 | 主控制器 |
| 2 | WiFi模块 | ESP8266 NodeMCU | 1 | 云端通信网关 |
| 3 | 温湿度传感器 | DHT11 | 1 | 环境数据采集 |
| 4 | LED灯 | 5mm LED | 若干 | 照明控制演示 |
| 5 | 继电器模块 | 5V单路继电器 | 1 | 风扇/电机控制 |
| 6 | 电源 | 5V/2A | 1 | 系统供电 |
| 7 | 杜邦线 | - | 若干 | 连接线材 |

### 3.2 硬件连接图

```
                                    ┌─────────────────┐
                                    │    5V 电源      │
                                    └────────┬────────┘
                                             │
                    ┌────────────────────────┼────────────────────────┐
                    │                        │                        │
                    ▼                        ▼                        ▼
            ┌───────────────┐        ┌───────────────┐        ┌───────────────┐
            │   ESP8266     │        │    STM32      │        │    DHT11      │
            │   NodeMCU     │        │  F103C8T6     │        │               │
            │               │        │               │        │    ┌───┐      │
            │  ┌─────────┐  │        │  ┌─────────┐  │        │    │   │      │
            │  │ GPIO4   │──┼────────┼──│ PA2(TX) │  │        │    │ S │      │
            │  │ (D2/RX) │  │        │  │         │  │        │    │ I │      │
            │  ├─────────┤  │        │  ├─────────┤  │        │    │ G │      │
            │  │ GPIO5   │──┼────────┼──│ PA3(RX) │  │        │    │ N │      │
            │  │ (D1/TX) │  │        │  │         │  │        │    │ A │      │
            │  ├─────────┤  │        │  ├─────────┤  │        │    │ L │      │
            │  │  GND    │──┼────────┼──│  GND    │──┼────────┼────│   │      │
            │  ├─────────┤  │        │  ├─────────┤  │        │    └─┬─┘      │
            │  │  3.3V   │  │        │  │  3.3V   │──┼────────┼──────┘        │
            │  └─────────┘  │        │  ├─────────┤  │        │    VCC       │
            │               │        │  │  PB1    │──┼────────┼───DATA       │
            │    WiFi天线   │        │  ├─────────┤  │        └───────────────┘
            │       ↑       │        │  │  PB0    │──┼─────┐
            └───────────────┘        │  ├─────────┤  │     │    ┌─────────┐
                    │                │  │  PB2    │──┼─────┼────│ 继电器  │
                    │                │  └─────────┘  │     │    │  模块   │
                    │                └───────────────┘     │    └────┬────┘
                    │                                      │         │
                    ▼                                      ▼         ▼
               ┌─────────┐                            ┌─────────┐ ┌─────────┐
               │ 路由器  │                            │  LED灯  │ │  风扇   │
               │ (WiFi)  │                            └─────────┘ └─────────┘
               └─────────┘
```

### 3.3 引脚对照表

#### ESP8266 引脚

| ESP8266引脚 | 功能 | 连接目标 |
|-------------|------|----------|
| GPIO4 (D2) | SoftSerial RX | STM32 PA2 (TX) |
| GPIO5 (D1) | SoftSerial TX | STM32 PA3 (RX) |
| GND | 地 | STM32 GND |
| 3.3V | 电源 | - |

#### STM32 引脚

| STM32引脚 | 功能 | 连接目标 |
|-----------|------|----------|
| PA2 | USART2_TX | ESP8266 GPIO4 |
| PA3 | USART2_RX | ESP8266 GPIO5 |
| PA9 | USART1_TX | USB-TTL (调试) |
| PA10 | USART1_RX | USB-TTL (调试) |
| PB0 | GPIO输出 | LED |
| PB1 | GPIO输入 | DHT11 DATA |
| PB2 | GPIO输出 | 继电器 IN |
| GND | 地 | 公共地 |
| 3.3V | 电源 | DHT11 VCC |

---

## 4. 项目文件结构

```
F:\app\
│
├── 📱 Android App (Kotlin + Jetpack Compose)
│   ├── app/
│   │   ├── build.gradle.kts                 # 应用构建配置
│   │   └── src/main/
│   │       ├── AndroidManifest.xml          # 应用清单
│   │       ├── java/com/smarthome/iot/
│   │       │   ├── MainActivity.kt          # 主Activity + 底部导航
│   │       │   ├── SmartHomeApp.kt          # Application类
│   │       │   │
│   │       │   ├── data/
│   │       │   │   ├── api/
│   │       │   │   │   ├── HuaweiIoTApi.kt          # 华为云API接口定义
│   │       │   │   │   └── HuaweiAuthInterceptor.kt # AK/SK签名拦截器
│   │       │   │   ├── model/
│   │       │   │   │   ├── Device.kt                # 设备数据模型
│   │       │   │   │   ├── Scene.kt                 # 场景数据模型
│   │       │   │   │   └── SensorData.kt            # 传感器数据模型
│   │       │   │   └── repository/
│   │       │   │       ├── DeviceRepository.kt      # 设备数据仓库
│   │       │   │       ├── SceneRepository.kt       # 场景数据仓库
│   │       │   │       └── ConfigRepository.kt      # 配置数据仓库
│   │       │   │
│   │       │   ├── di/
│   │       │   │   └── NetworkModule.kt     # Hilt依赖注入模块
│   │       │   │
│   │       │   ├── ui/
│   │       │   │   ├── theme/
│   │       │   │   │   ├── Color.kt         # 颜色定义
│   │       │   │   │   ├── Theme.kt         # Material3主题
│   │       │   │   │   └── Type.kt          # 字体样式
│   │       │   │   ├── components/
│   │       │   │   │   ├── DeviceCard.kt    # 设备卡片组件
│   │       │   │   │   ├── SceneCard.kt     # 场景卡片组件
│   │       │   │   │   ├── StatCard.kt      # 统计卡片组件
│   │       │   │   │   └── BrightnessSlider.kt # 亮度滑块组件
│   │       │   │   ├── screens/
│   │       │   │   │   ├── HomeScreen.kt        # 首页
│   │       │   │   │   ├── DeviceListScreen.kt  # 设备列表页
│   │       │   │   │   ├── DeviceDetailScreen.kt # 设备详情页
│   │       │   │   │   ├── SceneListScreen.kt   # 场景列表页
│   │       │   │   │   ├── SettingsScreen.kt    # 设置页
│   │       │   │   │   └── CloudConfigScreen.kt # 云端配置页
│   │       │   │   └── navigation/
│   │       │   │       └── NavGraph.kt      # 导航图定义
│   │       │   │
│   │       │   └── viewmodel/
│   │       │       ├── HomeViewModel.kt     # 首页业务逻辑
│   │       │       ├── DeviceViewModel.kt   # 设备控制业务逻辑
│   │       │       ├── ConfigViewModel.kt   # 配置页业务逻辑
│   │       │       └── SettingsViewModel.kt # 设置页业务逻辑
│   │       │
│   │       └── res/
│   │           ├── values/
│   │           │   ├── strings.xml          # 字符串资源
│   │           │   ├── colors.xml           # 颜色资源
│   │           │   └── themes.xml           # 主题资源
│   │           └── xml/
│   │               ├── backup_rules.xml
│   │               └── data_extraction_rules.xml
│   │
│   ├── build.gradle.kts                     # 项目构建配置
│   ├── settings.gradle.kts                  # 项目设置
│   └── gradle.properties                    # Gradle属性
│
├── 📡 ESP8266 (Arduino)
│   └── esp8266/
│       ├── esp8266_stm32_bridge.ino         # 主程序（与STM32通信版）
│       ├── esp8266_huawei_iot.ino           # 独立版（无STM32）
│       ├── platformio.ini                   # PlatformIO配置
│       ├── huawei_product_model.json        # 华为云产品模型
│       └── README.md                        # ESP8266开发说明
│
├── 🎛️ STM32 (HAL库)
│   └── stm32/
│       ├── protocol.h                       # 通信协议头文件
│       ├── protocol.c                       # 通信协议实现
│       ├── main_example.c                   # 主程序示例
│       └── README.md                        # STM32开发说明
│
├── 📚 文档
│   └── docs/
│       ├── 华为云IoTDA配置指南.md           # 华为云配置步骤
│       └── 参数配置模板.txt                 # 参数收集表
│
├── CONFIG.md                                # 配置说明
└── README.md                                # 本文档
```

---

## 5. 华为云IoTDA配置

### 5.1 所需参数汇总

| 参数名 | 用途 | 使用位置 |
|--------|------|----------|
| MQTT接入地址 | ESP8266连接云端 | ESP8266代码 |
| 设备ID | 设备唯一标识 | ESP8266代码 |
| 设备密钥 | 设备认证 | ESP8266代码 |
| API Endpoint | App调用云端API | Android App |
| 项目ID | API认证 | Android App |
| Access Key (AK) | API认证 | Android App |
| Secret Key (SK) | API认证 | Android App |

### 5.2 详细配置步骤

#### 步骤1：注册华为云账号

1. 访问 https://www.huaweicloud.com/
2. 点击「免费注册」
3. 完成手机号/邮箱注册
4. **必须完成实名认证**（个人认证即可）

#### 步骤2：开通IoTDA服务

1. 登录华为云控制台
2. 搜索「IoTDA」或「设备接入」
3. 选择「标准版」（有免费额度）
4. 选择区域：推荐「华北-北京四」
5. 点击「立即开通」

#### 步骤3：获取MQTT接入地址

**位置**：IoTDA控制台 → 总览 → 接入信息

```
找到「MQTT (1883)」对应的地址，格式如：
a]61234567.iot-mqtts.cn-north-4.myhuaweicloud.com
```

#### 步骤4：创建产品

1. IoTDA控制台 → 产品 → 创建产品
2. 填写信息：

| 字段 | 值 |
|------|-----|
| 产品名称 | ESP8266_SmartHome |
| 协议类型 | MQTT |
| 数据格式 | JSON |
| 所属行业 | 智慧城市 → 智能家居 |
| 设备类型 | 自定义类型 |

#### 步骤5：定义产品模型

在产品详情 → 模型定义中添加服务：

**LED服务 (service_id: LED)**

| 属性名 | 数据类型 | 访问权限 | 范围 |
|--------|----------|----------|------|
| switch | bool | 读写 | - |
| brightness | int | 读写 | 0-100 |

**Sensor服务 (service_id: Sensor)**

| 属性名 | 数据类型 | 访问权限 | 范围 |
|--------|----------|----------|------|
| temperature | decimal | 只读 | -40~80 |
| humidity | decimal | 只读 | 0~100 |
| light | int | 只读 | 0~65535 |

**Device服务 (service_id: Device)**

| 属性名 | 数据类型 | 访问权限 |
|--------|----------|----------|
| fan | bool | 读写 |
| motion | bool | 只读 |

#### 步骤6：注册设备

1. IoTDA控制台 → 设备 → 所有设备 → 注册设备
2. 选择产品，填写设备标识（如 `esp8266_001`）
3. 认证类型选择「密钥」
4. **保存设备ID和设备密钥**（密钥只显示一次！）

#### 步骤7：获取API凭证

**项目ID**：
1. 控制台右上角用户名 → 我的凭证
2. 切换到「API凭证」标签
3. 找到对应区域的项目ID

**AK/SK**：
1. 我的凭证 → 访问密钥
2. 点击「新增访问密钥」
3. 下载 `credentials.csv` 文件保存

### 5.3 参数填写位置

#### ESP8266代码
```cpp
const char* WIFI_SSID = "你的WiFi";
const char* WIFI_PASSWORD = "WiFi密码";
const char* MQTT_SERVER = "xxxxx.iot-mqtts.cn-north-4.myhuaweicloud.com";
const char* DEVICE_ID = "设备ID";
const char* DEVICE_SECRET = "设备密钥";
```

#### Android App (通过界面配置)
打开App → 设置 → 华为云IoT配置 → 填入参数 → 测试连接

---

## 6. ESP8266开发指南

### 6.1 开发环境搭建

#### 方式1：Arduino IDE

1. 安装Arduino IDE
2. 文件 → 首选项 → 附加开发板URL：
   ```
   http://arduino.esp8266.com/stable/package_esp8266com_index.json
   ```
3. 工具 → 开发板管理器 → 搜索ESP8266 → 安装
4. 安装库（工具 → 管理库）：
   - PubSubClient
   - ArduinoJson

#### 方式2：PlatformIO（推荐）

1. 安装VS Code
2. 安装PlatformIO插件
3. 打开`esp8266`文件夹
4. 自动安装依赖

### 6.2 代码说明

#### 主要功能模块

```cpp
// WiFi连接
void setupWiFi() { ... }

// MQTT连接与重连
void setupMQTT() { ... }
void reconnectMQTT() { ... }

// MQTT消息回调（接收云端命令）
void mqttCallback(char* topic, byte* payload, unsigned int length) { ... }

// 处理云端命令 → 转发STM32
void handleCloudCommand(String& payload) { ... }
void handlePropertySet(String& payload) { ... }

// 处理STM32数据 → 上报云端
void processStm32Data() { ... }
void parseStm32Frame(uint8_t* data, uint8_t len) { ... }
void reportToCloud() { ... }

// STM32串口通信
void sendToStm32(uint8_t cmd, uint8_t* data, uint8_t len) { ... }
```

#### MQTT主题

| 主题 | 方向 | 用途 |
|------|------|------|
| `$oc/devices/{id}/sys/properties/report` | 上行 | 属性上报 |
| `$oc/devices/{id}/sys/properties/set/#` | 下行 | 属性设置 |
| `$oc/devices/{id}/sys/commands/#` | 下行 | 命令下发 |

### 6.3 烧录与调试

1. 连接ESP8266到电脑
2. 选择正确的串口和开发板（NodeMCU 1.0）
3. 上传代码
4. 打开串口监视器（115200波特率）
5. 观察输出：

```
========================================
ESP8266-STM32 华为云IoTDA 网关
========================================

✓ STM32串口初始化完成 (9600bps)
正在连接WiFi: YourWiFi
.....
✓ WiFi连接成功！
  IP地址: 192.168.1.100
连接华为云... 成功！
✓ 已订阅云端主题
✓ 初始化完成，等待STM32数据...
```

---

## 7. STM32开发指南

### 7.1 开发环境

- **IDE**: Keil MDK / STM32CubeIDE
- **库**: HAL库
- **芯片**: STM32F103C8T6（可适配其他型号）

### 7.2 CubeMX配置

1. 创建新工程，选择STM32F103C8T6
2. 配置时钟：HSE 8MHz → 72MHz
3. 配置USART1：115200, 8N1（调试）
4. 配置USART2：9600, 8N1，开启中断（ESP8266通信）
5. 配置GPIO：PB0输出(LED)、PB2输出(继电器)
6. 生成代码

### 7.3 添加协议文件

将以下文件复制到工程：
- `protocol.h` - 协议定义
- `protocol.c` - 协议实现

### 7.4 主要代码逻辑

```c
// 初始化
Protocol_Init(&protocolHandler);
HAL_UART_Receive_IT(&huart2, &uart2RxByte, 1);

// 串口中断接收
void HAL_UART_RxCpltCallback(UART_HandleTypeDef *huart) {
    if (huart == &huart2) {
        if (Protocol_ProcessByte(&protocolHandler, uart2RxByte)) {
            // 收到完整帧，处理命令
            ProcessCommand(...);
        }
        HAL_UART_Receive_IT(&huart2, &uart2RxByte, 1);
    }
}

// 处理命令
void ProcessCommand(uint8_t cmd, uint8_t* data, uint8_t len) {
    switch (cmd) {
        case CMD_SET_LED:
            SetLED(data[0], data[1]);
            SendDeviceStatus();  // 执行后上报
            break;
        case CMD_QUERY_STATUS:
            SendDeviceStatus();
            SendSensorData();
            break;
    }
}

// 上报数据
void SendDeviceStatus() {
    uint8_t data[4] = {ledState, brightness, fanState, motion};
    ESP8266_SendFrame(CMD_REPORT_DEVICE_STATUS, data, 4);
}
```

---

## 8. Android App开发指南

### 8.1 开发环境

- **IDE**: Android Studio Hedgehog (2023.1.1)+
- **语言**: Kotlin
- **最低SDK**: Android 8.0 (API 26)
- **目标SDK**: Android 14 (API 34)

### 8.2 项目依赖

```kotlin
// Jetpack Compose
implementation(platform("androidx.compose:compose-bom:2023.10.01"))
implementation("androidx.compose.material3:material3")

// Navigation
implementation("androidx.navigation:navigation-compose:2.7.5")

// Hilt依赖注入
implementation("com.google.dagger:hilt-android:2.48")

// 网络请求
implementation("com.squareup.retrofit2:retrofit:2.9.0")
implementation("com.squareup.okhttp3:okhttp:4.12.0")

// 数据存储
implementation("androidx.datastore:datastore-preferences:1.0.0")
```

### 8.3 架构说明

采用 **MVVM** 架构：

```
┌─────────────┐     ┌─────────────┐     ┌─────────────┐
│    View     │ ←── │  ViewModel  │ ←── │ Repository  │
│  (Compose)  │     │   (State)   │     │   (Data)    │
└─────────────┘     └─────────────┘     └──────┬──────┘
                                               │
                                    ┌──────────┴──────────┐
                                    │                     │
                              ┌─────┴─────┐        ┌──────┴──────┐
                              │  Remote   │        │   Local     │
                              │ (Retrofit)│        │ (DataStore) │
                              └───────────┘        └─────────────┘
```

### 8.4 页面说明

| 页面 | 路由 | 功能 |
|------|------|------|
| HomeScreen | `/home` | 首页仪表盘、快捷场景、常用设备 |
| DeviceListScreen | `/devices` | 全部设备列表、筛选 |
| DeviceDetailScreen | `/device/{id}` | 设备详情、控制面板 |
| SceneListScreen | `/scenes` | 场景管理 |
| SettingsScreen | `/settings` | 应用设置 |
| CloudConfigScreen | `/cloud_config` | 华为云参数配置 |

### 8.5 华为云API调用

#### API签名认证

使用 AK/SK 进行 HMAC-SHA256 签名：

```kotlin
class HuaweiAuthInterceptor(
    private val accessKey: String,
    private val secretKey: String
) : Interceptor {
    override fun intercept(chain: Chain): Response {
        val signedRequest = signRequest(chain.request())
        return chain.proceed(signedRequest)
    }
    // ... 签名计算逻辑
}
```

#### 主要API

| API | 方法 | 用途 |
|-----|------|------|
| `/v5/iot/{project_id}/devices` | GET | 获取设备列表 |
| `/v5/iot/{project_id}/devices/{device_id}` | GET | 获取设备详情 |
| `/v5/iot/{project_id}/devices/{device_id}/shadow` | GET | 获取设备影子 |
| `/v5/iot/{project_id}/devices/{device_id}/shadow` | PUT | 设置期望属性 |
| `/v5/iot/{project_id}/devices/{device_id}/commands` | POST | 下发命令 |

### 8.6 构建与安装到手机

#### 方式1：USB调试安装（开发推荐）

**准备工作：**
1. 手机开启「开发者选项」和「USB调试」
   - 设置 → 关于手机 → 连续点击版本号7次
   - 设置 → 系统 → 开发者选项 → 开启USB调试
2. 用USB数据线连接手机和电脑

**安装步骤：**
1. Android Studio 打开项目根目录 `F:\app`
2. 等待 Gradle 同步完成（右下角进度条）
3. 顶部工具栏选择你的手机设备
4. 点击绿色「Run」按钮（或按 Shift+F10）
5. 等待编译完成，App会自动安装到手机

#### 方式2：生成APK安装包

**生成Debug APK（快速测试）：**
1. Android Studio 菜单：Build → Build Bundle(s) / APK(s) → Build APK(s)
2. 等待构建完成，点击右下角「locate」定位文件
3. APK位置：`app/build/outputs/apk/debug/app-debug.apk`

**生成Release APK（正式发布）：**
1. Android Studio 菜单：Build → Generate Signed Bundle / APK
2. 选择「APK」→ Next
3. 创建或选择签名密钥：
   - 点击「Create new...」创建新密钥
   - Key store path: 选择保存位置，如 `F:\app\keystore.jks`
   - 设置密码和别名
4. 选择「release」→ Finish
5. APK位置：`app/build/outputs/apk/release/app-release.apk`

**安装APK到手机：**
1. 将APK文件传输到手机（微信/QQ发送、USB拷贝等）
2. 手机上点击APK文件
3. 如提示「未知来源」，点击「设置」→ 允许安装
4. 点击「安装」完成

#### 方式3：命令行构建

```bash
# 进入项目目录
cd F:\app

# 构建Debug APK
./gradlew assembleDebug

# 构建Release APK（需要配置签名）
./gradlew assembleRelease

# APK输出位置
# Debug: app/build/outputs/apk/debug/app-debug.apk
# Release: app/build/outputs/apk/release/app-release.apk
```

### 8.7 App内云端配置

App支持**运行时配置**华为云参数，无需修改代码。

#### 配置入口
1. 打开App → 底部导航「我的」或「设置」
2. 点击「华为云IoT配置」或顶部连接状态卡片

#### 配置参数说明

| 参数 | 说明 | 获取位置 |
|------|------|----------|
| 接入地址 (Endpoint) | API服务地址 | IoTDA控制台 → 总览 → 接入信息 → HTTPS |
| 项目ID (Project ID) | 华为云项目标识 | 控制台右上角 → 我的凭证 → API凭证 |
| Access Key (AK) | 访问密钥ID | 我的凭证 → 访问密钥 → 新增访问密钥 |
| Secret Key (SK) | 访问密钥密码 | 创建AK时下载的credentials.csv文件 |

#### 配置界面功能

```
┌─────────────────────────────────────────┐
│  ← 云端配置                             │
├─────────────────────────────────────────┤
│                                         │
│              ┌────────┐                 │
│              │   ☁️   │                 │
│              └────────┘                 │
│           配置华为云IoT                  │
│                                         │
│  ┌─────────────────────────────────┐   │
│  │ 接入地址 (Endpoint)             │   │
│  │ [https://iotda.cn-north-4...]   │   │
│  │                                 │   │
│  │ 项目ID (Project ID)             │   │
│  │ [________________________]      │   │
│  │                                 │   │
│  │ Access Key (AK)                 │   │
│  │ [________________________]      │   │
│  │                                 │   │
│  │ Secret Key (SK)            👁️   │   │
│  │ [●●●●●●●●●●●●●●●●●●●●]         │   │
│  └─────────────────────────────────┘   │
│                                         │
│  ┌─────────────────────────────────┐   │
│  │     🔗 测试连接 (15秒超时)      │   │
│  └─────────────────────────────────┘   │
│                                         │
│  连接状态：                             │
│  ✓ 连接成功 - 配置已保存               │
│  ✗ 连接超时 - 请检查网络或参数         │
│  ✗ 认证失败 - 请检查AK/SK              │
│                                         │
└─────────────────────────────────────────┘
```

#### 配置流程

1. **输入参数**：填写4个必要参数
2. **测试连接**：点击按钮验证配置
   - 系统会尝试调用华为云API获取设备列表
   - **15秒超时**：超过15秒未响应自动判定失败
3. **查看结果**：
   - ✅ 成功：配置自动保存，返回设置页
   - ❌ 失败：显示错误原因，可重新修改
4. **开始使用**：返回首页即可查看和控制设备

#### 技术特性

- **动态生效**：配置保存后立即生效，无需重启App
- **安全存储**：使用Android DataStore加密存储敏感信息
- **超时保护**：15秒连接超时，避免无限等待
- **状态显示**：设置页显示云端连接状态和上次连接时间

---

## 9. 通信协议详解

### 9.1 ESP8266 ↔ STM32 串口协议

#### 帧格式

```
+------+------+------+------+----------+------+------+------+
| 0xAA | 0x55 | LEN  | CMD  | DATA...  | CHK  | 0x0D | 0x0A |
+------+------+------+------+----------+------+------+------+
  帧头1  帧头2  长度   命令    数据      校验   帧尾1  帧尾2
```

| 字段 | 长度 | 说明 |
|------|------|------|
| 帧头 | 2字节 | 固定 0xAA 0x55 |
| 长度 | 1字节 | CMD + DATA 的总字节数 |
| 命令 | 1字节 | 命令码 |
| 数据 | N字节 | 命令参数 |
| 校验 | 1字节 | LEN ^ CMD ^ DATA[0] ^ DATA[1] ^ ... |
| 帧尾 | 2字节 | 固定 0x0D 0x0A |

#### 命令码定义

**上行命令 (STM32 → ESP8266)**

| 命令 | 码值 | 数据格式 | 说明 |
|------|------|----------|------|
| CMD_REPORT_LED_STATUS | 0x01 | [开关, 亮度] | 上报LED状态 |
| CMD_REPORT_SENSOR_DATA | 0x02 | [温度H, 温度L, 湿度H, 湿度L, 光照H, 光照L] | 上报传感器 |
| CMD_REPORT_DEVICE_STATUS | 0x03 | [LED, 亮度, 风扇, 人体] | 上报全部状态 |
| CMD_HEARTBEAT | 0x04 | 无 | 心跳响应 |

**下行命令 (ESP8266 → STM32)**

| 命令 | 码值 | 数据格式 | 说明 |
|------|------|----------|------|
| CMD_SET_LED | 0x81 | [开关, 亮度] | 设置LED |
| CMD_SET_FAN | 0x83 | [开关] | 设置风扇 |
| CMD_SET_MOTOR | 0x84 | [开关, 速度] | 设置电机 |
| CMD_QUERY_STATUS | 0x85 | 无 | 查询状态 |

#### 示例

**开灯命令**（亮度100%）：
```
AA 55 03 81 01 64 E7 0D 0A
│  │  │  │  │  │  │  │  └─ 帧尾2
│  │  │  │  │  │  │  └──── 帧尾1
│  │  │  │  │  │  └─────── 校验 (03^81^01^64=E7)
│  │  │  │  │  └────────── 亮度 100 (0x64)
│  │  │  │  └───────────── 开关 1=开
│  │  │  └──────────────── 命令 CMD_SET_LED
│  │  └─────────────────── 长度 3 (命令1+数据2)
│  └────────────────────── 帧头2
└───────────────────────── 帧头1
```

**传感器数据上报**（温度25.6°C，湿度60.5%，光照1000）：
```
AA 55 07 02 01 00 02 59 03 E8 XX 0D 0A
           │  │     │     │     └─ 校验
           │  │     │     └─────── 光照 0x03E8 = 1000
           │  │     └───────────── 湿度 0x0259 = 601 → 60.1%
           │  └─────────────────── 温度 0x0100 = 256 → 25.6°C
           └────────────────────── 命令 CMD_REPORT_SENSOR_DATA
```

### 9.2 华为云MQTT协议

#### 上报属性

**主题**: `$oc/devices/{device_id}/sys/properties/report`

**Payload**:
```json
{
    "services": [
        {
            "service_id": "LED",
            "properties": {
                "switch": true,
                "brightness": 80
            }
        },
        {
            "service_id": "Sensor",
            "properties": {
                "temperature": 25.6,
                "humidity": 60.5,
                "light": 1000
            }
        }
    ]
}
```

#### 接收属性设置

**主题**: `$oc/devices/{device_id}/sys/properties/set/request_id=xxx`

**Payload**:
```json
{
    "services": [
        {
            "service_id": "LED",
            "properties": {
                "switch": true,
                "brightness": 80
            }
        }
    ]
}
```

**响应主题**: `$oc/devices/{device_id}/sys/properties/set/response/request_id=xxx`

**响应Payload**:
```json
{
    "result_code": 0
}
```

---

## 10. 功能说明

### 10.1 首页 (HomeScreen)

```
┌─────────────────────────────────────────┐
│  智能家居                    🔔 刷新    │
│  欢迎回家                               │
├─────────────────────────────────────────┤
│  ┌─────────────────────────────────┐   │
│  │  📊 设备状态                     │   │
│  │  ┌───────┬───────┬───────┐     │   │
│  │  │  10   │   8   │   2   │     │   │
│  │  │全部设备│  在线  │  离线  │     │   │
│  │  └───────┴───────┴───────┘     │   │
│  └─────────────────────────────────┘   │
│                                         │
│  快捷场景                    查看全部 > │
│  ┌────┐ ┌────┐ ┌────┐ ┌────┐         │
│  │ 🏠 │ │ 🚪 │ │ 😴 │ │ 🎬 │         │
│  │回家│ │离家│ │睡眠│ │观影│          │
│  └────┘ └────┘ └────┘ └────┘         │
│                                         │
│  常用设备                    查看全部 > │
│  ┌─────────────┐ ┌─────────────┐      │
│  │ 💡 客厅灯    │ │ 💡 卧室灯   │      │
│  │ ● 在线  🔘  │ │ ● 在线  🔘 │      │
│  └─────────────┘ └─────────────┘      │
│  ┌─────────────┐ ┌─────────────┐      │
│  │ 🌡️ 温湿度   │ │ 💨 风扇     │      │
│  │ 25°C 60%   │ │ ○ 离线      │      │
│  └─────────────┘ └─────────────┘      │
└─────────────────────────────────────────┘
```

### 10.2 设备控制 (DeviceDetailScreen)

```
┌─────────────────────────────────────────┐
│  ← 客厅LED灯                    刷新 ⚙️ │
├─────────────────────────────────────────┤
│                                         │
│         ┌─────────────────┐             │
│         │                 │             │
│         │    ┌───────┐    │             │
│         │    │  💡   │    │  ← 点击开关 │
│         │    └───────┘    │             │
│         │                 │             │
│         │     已开启      │             │
│         │   点击按钮切换   │             │
│         └─────────────────┘             │
│                                         │
│  ┌─────────────────────────────────┐   │
│  │ ☀️ 亮度                    80%  │   │
│  │ ═══════════════════○───────    │   │
│  │ [25%] [50%] [75%] [100%]       │   │
│  └─────────────────────────────────┘   │
│                                         │
│  ┌─────────────────────────────────┐   │
│  │ 设备信息                         │   │
│  │ 设备ID    6xxxxx-xxxx-xxxx      │   │
│  │ 产品ID    ESP8266_SmartHome     │   │
│  │ 设备类型  LED灯                  │   │
│  │ 连接状态  ● 在线                 │   │
│  └─────────────────────────────────┘   │
└─────────────────────────────────────────┘
```

### 10.3 云端配置 (CloudConfigScreen)

```
┌─────────────────────────────────────────┐
│  ← 云端配置                        🗑️  │
├─────────────────────────────────────────┤
│                                         │
│              ┌────────┐                 │
│              │   ☁️   │                 │
│              └────────┘                 │
│           配置华为云IoT                  │
│        请输入华为云IoTDA连接参数         │
│                                         │
│  ┌─────────────────────────────────┐   │
│  │ ☁️ 接入地址 (Endpoint)           │   │
│  │ https://iotda.cn-north-4...     │   │
│  │                                  │   │
│  │ 📁 项目ID (Project ID)           │   │
│  │ ________________________________ │   │
│  │                                  │   │
│  │ 🔑 Access Key (AK)               │   │
│  │ ________________________________ │   │
│  │                                  │   │
│  │ 🔒 Secret Key (SK)           👁️  │   │
│  │ ●●●●●●●●●●●●●●●●●●●●●●●●●●●●●●  │   │
│  └─────────────────────────────────┘   │
│                                         │
│  ┌─────────────────────────────────┐   │
│  │           🔗 测试连接            │   │
│  └─────────────────────────────────┘   │
│                                         │
│  ┌─────────────────────────────────┐   │
│  │ ℹ️ 获取参数说明                   │   │
│  │ • 接入地址：IoTDA控制台 → 总览    │   │
│  │ • 项目ID：我的凭证 → API凭证      │   │
│  │ • AK/SK：我的凭证 → 访问密钥      │   │
│  └─────────────────────────────────┘   │
└─────────────────────────────────────────┘
```

---

## 11. 部署与测试

### 11.1 部署顺序

```
1. 华为云配置
   └── 创建产品 → 定义模型 → 注册设备 → 获取凭证

2. ESP8266烧录
   └── 修改WiFi和设备参数 → 上传代码 → 验证云端连接

3. STM32烧录
   └── CubeMX生成工程 → 添加协议文件 → 编译烧录

4. 硬件连接
   └── ESP8266 ↔ STM32串口 → 外设连接

5. Android App
   └── 编译安装 → 配置云端参数 → 测试控制
```

### 11.2 测试检查清单

#### ESP8266测试

- [ ] WiFi连接成功
- [ ] MQTT连接华为云成功
- [ ] 订阅主题成功
- [ ] 串口接收STM32数据正常
- [ ] 云端下发命令能转发到串口

#### STM32测试

- [ ] 串口接收ESP8266数据正常
- [ ] 命令解析正确
- [ ] LED控制正常
- [ ] 传感器数据读取正常
- [ ] 数据上报帧格式正确

#### Android App测试

- [ ] 云端配置保存成功
- [ ] 连接测试通过
- [ ] 设备列表加载正常
- [ ] 设备控制响应正常
- [ ] 状态刷新正常

### 11.3 调试技巧

#### ESP8266调试

```cpp
// 开启详细日志
Serial.println("[MQTT] 收到消息: " + topicStr);
Serial.println("[STM32] 发送帧: ");
for (int i = 0; i < len; i++) {
    Serial.printf("%02X ", frame[i]);
}
```

#### STM32调试

```c
// 使用USART1输出调试信息
printf("收到命令: 0x%02X\r\n", cmd);
printf("LED状态: %d, 亮度: %d\r\n", ledState, brightness);
```

#### 华为云调试

1. IoTDA控制台 → 设备 → 设备详情 → 设备影子
2. 查看上报的属性值是否正确
3. 使用「命令下发」功能测试

---

## 12. 常见问题

### 12.1 ESP8266相关

**Q: WiFi连接失败**
- 检查SSID和密码是否正确
- 确认WiFi是2.4GHz（ESP8266不支持5GHz）
- 检查路由器是否开启MAC过滤

**Q: MQTT连接失败**
- 检查MQTT地址是否正确（注意不是API地址）
- 检查设备ID和密钥是否匹配
- 查看华为云设备是否已注册

**Q: 串口通信异常**
- 检查TX/RX是否交叉连接
- 确认双方波特率都是9600
- 检查是否共地

### 12.2 STM32相关

**Q: 串口中断不触发**
- 检查是否调用了 `HAL_UART_Receive_IT`
- 检查NVIC中断是否使能
- 检查中断优先级

**Q: 校验失败**
- 手动计算校验值对比
- 检查字节序是否正确

### 12.3 Android App相关

**Q: 连接测试超时**
- 检查网络连接
- 检查Endpoint地址格式
- 检查AK/SK是否正确
- 检查手机时间是否准确

**Q: 设备列表为空**
- 确认项目ID正确
- 确认设备已注册且在该项目下
- 检查AK/SK权限

**Q: 控制无响应**
- 检查设备是否在线
- 查看华为云日志
- 检查产品模型是否正确

### 12.4 华为云相关

**Q: API返回401**
- AK/SK错误或过期
- 签名计算错误
- 系统时间不准确

**Q: API返回403**
- IAM权限不足
- 需要添加IoTDA相关权限

**Q: 设备显示离线**
- ESP8266未连接或断开
- 心跳超时
- 网络不稳定

---

## 13. 扩展开发

### 13.1 添加新传感器

1. **STM32端**
   - 添加传感器驱动代码
   - 在`SendSensorData()`中添加数据

2. **协议扩展**
   - 如需新命令，在`protocol.h`添加定义

3. **ESP8266端**
   - 在`parseStm32Frame()`中添加解析
   - 在`reportToCloud()`中添加上报

4. **华为云**
   - 产品模型中添加新属性

5. **Android App**
   - 数据模型添加字段
   - UI添加展示组件

### 13.2 添加新控制功能

1. **定义命令码** (protocol.h)
   ```c
   #define CMD_SET_RGB     0x86  // RGB灯控制
   ```

2. **STM32实现**
   ```c
   case CMD_SET_RGB:
       SetRGB(data[0], data[1], data[2]);
       break;
   ```

3. **ESP8266转发**
   ```cpp
   if (cmdName == "RGB_Control") {
       uint8_t data[3] = {r, g, b};
       sendToStm32(CMD_SET_RGB, data, 3);
   }
   ```

4. **华为云模型**
   - 添加RGB服务和属性

5. **App界面**
   - 添加颜色选择器组件

### 13.3 添加定时任务

可使用华为云IoTDA的规则引擎：

1. IoTDA控制台 → 规则 → 创建规则
2. 设置触发条件（定时/设备状态）
3. 设置执行动作（下发命令）

### 13.4 添加语音控制

可对接华为HiLink或第三方语音助手：

1. 实现OAuth认证
2. 开发云云对接接口
3. 配置技能

---

## 附录

### A. 参考资料

- [华为云IoTDA官方文档](https://support.huaweicloud.com/iotda/index.html)
- [ESP8266 Arduino Core文档](https://arduino-esp8266.readthedocs.io/)
- [STM32 HAL库参考手册](https://www.st.com/resource/en/user_manual/um1725-description-of-stm32f4-hal-and-lowlayer-drivers-stmicroelectronics.pdf)
- [Jetpack Compose官方文档](https://developer.android.com/jetpack/compose)

### B. 版本历史

| 版本 | 日期 | 更新内容 |
|------|------|----------|
| 1.0.0 | 2024-01 | 初始版本 |

### C. 联系方式

如有问题，请通过以下方式联系：

- 提交Issue
- 发送邮件

---

**祝你开发顺利！** 🎉
