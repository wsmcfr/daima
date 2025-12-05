# 智能家居App配置说明

## 项目结构

```
app/
├── build.gradle.kts          # 应用级构建配置
├── src/main/
│   ├── AndroidManifest.xml   # 应用清单
│   └── java/com/smarthome/iot/
│       ├── MainActivity.kt   # 主Activity
│       ├── SmartHomeApp.kt   # Application类
│       ├── data/
│       │   ├── api/          # 华为云IoT API接口
│       │   ├── model/        # 数据模型
│       │   └── repository/   # 数据仓库
│       ├── di/               # 依赖注入
│       ├── ui/
│       │   ├── components/   # 可复用UI组件
│       │   ├── navigation/   # 导航配置
│       │   ├── screens/      # 页面
│       │   └── theme/        # 主题配置
│       └── viewmodel/        # ViewModel
```

## 华为云IoTDA配置

### 步骤1：创建华为云账号和IoTDA实例

1. 访问 [华为云官网](https://www.huaweicloud.com/)
2. 注册账号并完成实名认证
3. 进入控制台，搜索"IoTDA"
4. 创建IoTDA实例（可选择免费版）

### 步骤2：获取配置参数

在华为云控制台获取以下信息：

| 参数 | 说明 | 获取位置 |
|------|------|----------|
| Endpoint | IoTDA接入地址 | IoTDA控制台 > 总览 > 平台接入地址 |
| Project ID | 项目ID | 控制台右上角 > 我的凭证 > API凭证 |
| AK | Access Key | IAM > 我的凭证 > 访问密钥 |
| SK | Secret Key | IAM > 我的凭证 > 访问密钥 |

### 步骤3：配置App

编辑 `app/build.gradle.kts`，修改以下配置：

```kotlin
defaultConfig {
    // ...
    buildConfigField("String", "HUAWEI_IOT_ENDPOINT", "\"https://iotda.cn-north-4.myhuaweicloud.com\"")
    buildConfigField("String", "HUAWEI_PROJECT_ID", "\"你的项目ID\"")
    buildConfigField("String", "HUAWEI_AK", "\"你的AccessKey\"")
    buildConfigField("String", "HUAWEI_SK", "\"你的SecretKey\"")
}
```

## ESP8266设备端配置

### 设备产品模型

在华为云IoTDA创建产品时，建议使用以下服务模型：

#### LED服务（service_id: LED）

| 属性名 | 类型 | 说明 |
|--------|------|------|
| switch | boolean | 开关状态 |
| brightness | int (0-100) | 亮度百分比 |
| color | string | 颜色值（如 #FFFFFF） |

#### 传感器服务（service_id: Sensor）

| 属性名 | 类型 | 说明 |
|--------|------|------|
| temperature | float | 温度（°C） |
| humidity | float | 湿度（%） |
| light | int | 光照强度 |

### ESP8266 MQTT连接示例

```cpp
// 华为云IoT MQTT连接参数
const char* mqtt_server = "your-iotda-endpoint";
const int mqtt_port = 1883;
const char* device_id = "your_device_id";
const char* device_secret = "your_device_secret";

// 上报属性主题
String topic_report = "$oc/devices/" + String(device_id) + "/sys/properties/report";

// 属性上报消息格式
{
    "services": [{
        "service_id": "LED",
        "properties": {
            "switch": true,
            "brightness": 80
        }
    }]
}
```

## 功能说明

### 1. 首页（HomeScreen）
- 设备状态概览
- 快捷场景切换
- 常用设备控制
- 环境数据展示

### 2. 设备控制（DeviceDetailScreen）
- 设备开关控制
- LED亮度调节
- 设备信息查看
- 实时状态同步

### 3. 场景管理（SceneListScreen）
- 预设场景（回家、离家、睡眠、观影）
- 场景一键执行
- 自定义场景（待实现）

### 4. 设置（SettingsScreen）
- 云端配置
- 主题切换
- 消息通知
- 关于信息

## 构建和运行

### 环境要求
- Android Studio Hedgehog (2023.1.1) 或更高版本
- JDK 17
- Android SDK 34
- Gradle 8.4

### 构建步骤

1. 使用Android Studio打开项目
2. 等待Gradle同步完成
3. 配置华为云IoTDA参数
4. 连接Android设备或启动模拟器
5. 点击运行

### 常见问题

**Q: 编译报错找不到Hilt？**
A: 确保已正确配置Hilt插件，清理项目后重新构建。

**Q: 网络请求失败？**
A: 1. 检查华为云配置是否正确
   2. 检查网络连接
   3. 查看Logcat中的详细错误信息

**Q: 设备状态不更新？**
A: 确保ESP8266设备已正确连接华为云，并按照规定格式上报属性。

## 后续扩展

- [ ] 添加设备注册功能
- [ ] 实现定时任务
- [ ] 添加历史数据图表
- [ ] 支持多设备组控制
- [ ] 添加语音控制
- [ ] 接入更多传感器类型
