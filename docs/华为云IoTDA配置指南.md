# 华为云 IoTDA 配置完整指南

## 你需要提供的参数汇总

| 参数 | 用途 | 获取位置 |
|------|------|----------|
| **MQTT接入地址** | ESP8266连接云端 | IoTDA控制台 → 总览 |
| **设备ID** | ESP8266设备标识 | 注册设备时生成 |
| **设备密钥** | ESP8266认证 | 注册设备时生成 |
| **项目ID** | App调用API | 我的凭证 → API凭证 |
| **AK (Access Key)** | App API认证 | IAM → 访问密钥 |
| **SK (Secret Key)** | App API认证 | IAM → 访问密钥 |

---

## 第一部分：注册华为云账号

### 1.1 访问华为云官网

浏览器打开：https://www.huaweicloud.com/

### 1.2 注册账号

1. 点击右上角 **「免费注册」**
2. 选择注册方式（手机号/邮箱）
3. 填写信息，完成注册

### 1.3 实名认证（必须）

1. 登录后，点击右上角用户名 → **「账号中心」**
2. 左侧菜单 → **「实名认证」**
3. 选择 **「个人认证」**
4. 按提示完成身份验证

> ⚠️ 不完成实名认证无法使用IoTDA服务

---

## 第二部分：开通IoTDA服务

### 2.1 进入IoTDA控制台

1. 登录华为云控制台
2. 顶部搜索框输入 **「IoTDA」** 或 **「设备接入」**
3. 点击进入 **「设备接入 IoTDA」**

### 2.2 开通服务

1. 首次进入会提示开通服务
2. 选择 **「标准版」**（有免费额度）
3. 选择区域：**「华北-北京四」** (推荐，延迟低)
4. 点击 **「立即开通」**

### 2.3 获取 MQTT 接入地址 ⭐

开通后，在 **「总览」** 页面：

1. 找到 **「接入信息」** 区域
2. 复制 **「MQTT(1883)」** 对应的地址

```
示例地址：
a]61234567.iot-mqtts.cn-north-4.myhuaweicloud.com

ESP8266代码填写：
const char* MQTT_SERVER = "a]61234567.iot-mqtts.cn-north-4.myhuaweicloud.com";
```

---

## 第三部分：创建产品

### 3.1 进入产品管理

左侧菜单 → **「产品」** → **「产品列表」**

### 3.2 创建产品

点击 **「创建产品」**，填写：

| 字段 | 填写内容 |
|------|----------|
| 产品名称 | `ESP8266_SmartHome` |
| 协议类型 | `MQTT` |
| 数据格式 | `JSON` |
| 厂商名称 | 随意填写 |
| 所属行业 | `智慧城市` → `智能家居` |
| 设备类型 | `自定义类型` |

点击 **「确定」** 创建产品

### 3.3 定义产品模型（重要）

创建产品后，点击产品名称进入详情，选择 **「模型定义」** 标签

#### 添加 LED 服务

1. 点击 **「添加服务」**
2. 填写：
   - 服务ID：`LED`
   - 服务类型：`LED`
   - 服务描述：`LED灯控制`

3. 点击服务旁的 **「添加属性」**，添加以下属性：

| 属性名 | 数据类型 | 访问权限 | 取值范围 |
|--------|----------|----------|----------|
| `switch` | `布尔值(bool)` | `读写` | - |
| `brightness` | `整数(int)` | `读写` | 0-100 |

#### 添加 Sensor 服务

1. 点击 **「添加服务」**
2. 填写：
   - 服务ID：`Sensor`
   - 服务类型：`Sensor`

3. 添加属性：

| 属性名 | 数据类型 | 访问权限 | 取值范围 |
|--------|----------|----------|----------|
| `temperature` | `小数(decimal)` | `只读` | -40 ~ 80 |
| `humidity` | `小数(decimal)` | `只读` | 0 ~ 100 |
| `light` | `整数(int)` | `只读` | 0 ~ 65535 |

#### 添加 Device 服务（可选）

| 属性名 | 数据类型 | 访问权限 |
|--------|----------|----------|
| `fan` | `布尔值(bool)` | `读写` |
| `motion` | `布尔值(bool)` | `只读` |

---

## 第四部分：注册设备

### 4.1 进入设备管理

左侧菜单 → **「设备」** → **「所有设备」**

### 4.2 注册设备

点击 **「注册设备」**，填写：

| 字段 | 填写内容 |
|------|----------|
| 所属产品 | 选择刚创建的 `ESP8266_SmartHome` |
| 设备标识码 | 自定义，如 `esp8266_001` |
| 设备名称 | `客厅LED灯` |
| 认证类型 | `密钥` |

点击 **「确定」**

### 4.3 获取设备ID和密钥 ⭐

注册成功后，弹窗显示：

```
设备ID: 6xxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx
设备密钥: xxxxxxxxxxxxxxxx
```

> ⚠️ **重要**：设备密钥只显示一次！请立即复制保存！

如果忘记密钥，可以在设备列表点击 **「更多」** → **「重置密钥」**

```
ESP8266代码填写：
const char* DEVICE_ID = "6xxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx";
const char* DEVICE_SECRET = "xxxxxxxxxxxxxxxx";
```

---

## 第五部分：获取API凭证（App使用）

### 5.1 获取项目ID ⭐

1. 点击控制台右上角 **用户名**
2. 选择 **「我的凭证」**
3. 切换到 **「API凭证」** 标签
4. 找到你使用的区域（如 `cn-north-4`），复制 **「项目ID」**

```
示例：
项目ID: 0a2b3c4d5e6f7g8h9i0j1k2l3m4n5o6p

App配置填写：
buildConfigField("String", "HUAWEI_PROJECT_ID", "\"0a2b3c4d5e6f7g8h9i0j1k2l3m4n5o6p\"")
```

### 5.2 创建访问密钥 (AK/SK) ⭐

1. 在 **「我的凭证」** 页面
2. 切换到 **「访问密钥」** 标签
3. 点击 **「新增访问密钥」**
4. 按提示验证身份
5. 下载 `credentials.csv` 文件

打开CSV文件，内容如下：

```csv
User Name,Access Key Id,Secret Access Key
your_username,ABCDEFGHIJKLMNOPQRST,xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx
```

```
App配置填写：
buildConfigField("String", "HUAWEI_AK", "\"ABCDEFGHIJKLMNOPQRST\"")
buildConfigField("String", "HUAWEI_SK", "\"xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx\"")
```

> ⚠️ **安全提醒**：AK/SK是敏感信息，不要上传到公开代码仓库！

---

## 第六部分：获取API Endpoint

### 6.1 确定Endpoint格式

App调用API的地址格式：

```
https://iotda.{区域}.myhuaweicloud.com
```

常用区域：

| 区域 | Endpoint |
|------|----------|
| 华北-北京四 | `https://iotda.cn-north-4.myhuaweicloud.com` |
| 华东-上海一 | `https://iotda.cn-east-3.myhuaweicloud.com` |
| 华南-广州 | `https://iotda.cn-south-1.myhuaweicloud.com` |

```
App配置填写：
buildConfigField("String", "HUAWEI_IOT_ENDPOINT", "\"https://iotda.cn-north-4.myhuaweicloud.com\"")
```

---

## 第七部分：参数汇总与填写位置

### ESP8266 代码 (`esp8266_stm32_bridge.ino`)

```cpp
// WiFi配置
const char* WIFI_SSID = "你的WiFi名称";
const char* WIFI_PASSWORD = "你的WiFi密码";

// 华为云配置
const char* MQTT_SERVER = "xxxxxx.iot-mqtts.cn-north-4.myhuaweicloud.com";  // 第二部分获取
const int MQTT_PORT = 1883;

const char* DEVICE_ID = "6xxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx";  // 第四部分获取
const char* DEVICE_SECRET = "xxxxxxxxxxxxxxxx";                   // 第四部分获取
```

### Android App (`app/build.gradle.kts`)

```kotlin
defaultConfig {
    // ...

    // 华为云IoT配置
    buildConfigField("String", "HUAWEI_IOT_ENDPOINT", "\"https://iotda.cn-north-4.myhuaweicloud.com\"")
    buildConfigField("String", "HUAWEI_PROJECT_ID", "\"你的项目ID\"")      // 第五部分获取
    buildConfigField("String", "HUAWEI_AK", "\"你的AccessKey\"")           // 第五部分获取
    buildConfigField("String", "HUAWEI_SK", "\"你的SecretKey\"")           // 第五部分获取
}
```

---

## 第八部分：验证配置

### 8.1 验证ESP8266连接

1. 烧录代码到ESP8266
2. 打开串口监视器（115200）
3. 观察输出：

```
✓ WiFi连接成功！
  IP地址: 192.168.1.100
连接华为云... 成功！
✓ 已订阅云端主题
```

### 8.2 验证设备在线

1. 进入华为云IoTDA控制台
2. 设备 → 所有设备
3. 查看设备状态是否显示 **「在线」**

### 8.3 验证数据上报

1. 点击设备名称进入详情
2. 选择 **「设备影子」** 标签
3. 查看是否有上报的属性数据

### 8.4 验证命令下发

1. 在设备详情页，选择 **「命令」** 标签
2. 点击 **「同步命令下发」**
3. 选择服务和命令，填写参数
4. 点击下发，观察ESP8266串口输出

---

## 常见问题

### Q: 设备一直显示离线？

1. 检查MQTT地址是否正确（注意是MQTT地址，不是API地址）
2. 检查设备ID和密钥是否匹配
3. 检查ESP8266网络是否正常
4. 查看串口输出的错误信息

### Q: App获取不到设备列表？

1. 检查项目ID是否正确
2. 检查AK/SK是否正确
3. 确认App中的Endpoint区域与IoTDA实例区域一致
4. 检查设备是否已注册到该项目下

### Q: 命令下发设备没反应？

1. 检查产品模型中是否定义了对应的服务和属性
2. 检查命令格式是否正确
3. 查看ESP8266串口是否收到命令
4. 检查STM32是否正确解析并执行

### Q: 提示"认证失败"？

1. AK/SK可能已过期，重新生成
2. 检查系统时间是否正确（签名与时间相关）
3. 确认AK/SK没有多余空格

---

## 费用说明

华为云IoTDA标准版提供免费额度：

| 项目 | 免费额度 |
|------|----------|
| 设备数量 | 1000台 |
| 消息数量 | 100万条/月 |
| 连接时长 | 不限 |

对于个人学习项目，免费额度完全够用。

---

## 下一步

配置完成后：

1. 先测试ESP8266单独连接华为云
2. 再连接STM32，测试完整链路
3. 最后配置App，实现手机控制

有问题可以查看华为云官方文档：
https://support.huaweicloud.com/iotda/index.html
