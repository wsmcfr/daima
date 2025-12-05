/**
 * STM32 主程序示例
 * 展示如何与ESP8266通信，实现智能家居控制
 *
 * 硬件连接:
 * - USART1: 调试串口 (PA9-TX, PA10-RX)
 * - USART2: ESP8266通信 (PA2-TX, PA3-RX)
 * - LED: PB0
 * - DHT11: PB1
 * - 风扇/继电器: PB2
 *
 * 注意: 这是示例代码，需要根据你的实际硬件和HAL库进行调整
 */

#include "stm32f1xx_hal.h"
#include "protocol.h"
#include <stdio.h>
#include <string.h>

// ==================== 硬件定义 ====================
#define LED_PIN         GPIO_PIN_0
#define LED_PORT        GPIOB
#define FAN_PIN         GPIO_PIN_2
#define FAN_PORT        GPIOB

// ==================== 全局变量 ====================
UART_HandleTypeDef huart1;  // 调试串口
UART_HandleTypeDef huart2;  // ESP8266串口

ProtocolHandler protocolHandler;
uint8_t uart2RxByte;
uint8_t txBuffer[64];

// 设备状态
typedef struct {
    uint8_t ledState;
    uint8_t ledBrightness;
    uint8_t fanState;
    int16_t temperature;    // 温度 * 10
    int16_t humidity;       // 湿度 * 10
    uint16_t lightLevel;
    uint8_t motionDetected;
} DeviceState;

DeviceState device = {0, 100, 0, 250, 600, 500, 0};

// ==================== 函数声明 ====================
void SystemClock_Config(void);
void GPIO_Init(void);
void USART1_Init(void);
void USART2_Init(void);
void ProcessCommand(uint8_t cmd, uint8_t* data, uint8_t len);
void SendDeviceStatus(void);
void SendSensorData(void);
void SetLED(uint8_t state, uint8_t brightness);
void SetFan(uint8_t state);
void ESP8266_SendFrame(uint8_t cmd, uint8_t* data, uint8_t len);

// ==================== 主函数 ====================
int main(void)
{
    HAL_Init();
    SystemClock_Config();
    GPIO_Init();
    USART1_Init();
    USART2_Init();

    Protocol_Init(&protocolHandler);

    printf("STM32 智能家居控制器启动\r\n");
    printf("等待ESP8266连接...\r\n");

    // 启动UART2接收中断
    HAL_UART_Receive_IT(&huart2, &uart2RxByte, 1);

    // 启动后上报一次状态
    HAL_Delay(1000);
    SendDeviceStatus();

    uint32_t lastReportTime = 0;

    while (1)
    {
        // 定时上报传感器数据 (每5秒)
        if (HAL_GetTick() - lastReportTime > 5000) {
            lastReportTime = HAL_GetTick();

            // 这里应该读取真实传感器数据
            // 示例: 模拟温湿度波动
            device.temperature = 250 + (HAL_GetTick() % 50) - 25;  // 22.5-27.5°C
            device.humidity = 600 + (HAL_GetTick() % 100) - 50;    // 55-65%

            SendSensorData();
        }

        HAL_Delay(100);
    }
}

// ==================== UART2 接收中断回调 ====================
void HAL_UART_RxCpltCallback(UART_HandleTypeDef *huart)
{
    if (huart == &huart2) {
        // 处理接收到的字节
        if (Protocol_ProcessByte(&protocolHandler, uart2RxByte)) {
            // 收到完整帧，处理命令
            uint8_t cmd = Protocol_GetCommand(&protocolHandler);
            uint8_t* data = Protocol_GetData(&protocolHandler);
            uint8_t len = Protocol_GetDataLength(&protocolHandler);

            ProcessCommand(cmd, data, len);

            // 重置协议处理器
            Protocol_Init(&protocolHandler);
        }

        // 继续接收
        HAL_UART_Receive_IT(&huart2, &uart2RxByte, 1);
    }
}

// ==================== 处理ESP8266下发的命令 ====================
void ProcessCommand(uint8_t cmd, uint8_t* data, uint8_t len)
{
    printf("收到命令: 0x%02X, 长度: %d\r\n", cmd, len);

    switch (cmd) {
        case CMD_SET_LED:
            // data[0]=开关, data[1]=亮度
            if (len >= 2) {
                SetLED(data[0], data[1]);
                printf("LED: %s, 亮度: %d%%\r\n", data[0] ? "开" : "关", data[1]);
                // 执行后上报状态
                SendDeviceStatus();
            }
            break;

        case CMD_SET_FAN:
            // data[0]=开关
            if (len >= 1) {
                SetFan(data[0]);
                printf("风扇: %s\r\n", data[0] ? "开" : "关");
                SendDeviceStatus();
            }
            break;

        case CMD_QUERY_STATUS:
            // 查询状态，立即上报
            printf("收到状态查询\r\n");
            SendDeviceStatus();
            SendSensorData();
            break;

        default:
            printf("未知命令: 0x%02X\r\n", cmd);
            break;
    }
}

// ==================== 发送设备状态到ESP8266 ====================
void SendDeviceStatus(void)
{
    uint8_t data[4];
    data[0] = device.ledState;
    data[1] = device.ledBrightness;
    data[2] = device.fanState;
    data[3] = device.motionDetected;

    ESP8266_SendFrame(CMD_REPORT_DEVICE_STATUS, data, 4);
    printf("上报设备状态: LED=%d, 亮度=%d, 风扇=%d\r\n",
           device.ledState, device.ledBrightness, device.fanState);
}

// ==================== 发送传感器数据到ESP8266 ====================
void SendSensorData(void)
{
    uint8_t data[6];
    // 温度 (高字节在前)
    data[0] = (device.temperature >> 8) & 0xFF;
    data[1] = device.temperature & 0xFF;
    // 湿度
    data[2] = (device.humidity >> 8) & 0xFF;
    data[3] = device.humidity & 0xFF;
    // 光照
    data[4] = (device.lightLevel >> 8) & 0xFF;
    data[5] = device.lightLevel & 0xFF;

    ESP8266_SendFrame(CMD_REPORT_SENSOR_DATA, data, 6);
    printf("上报传感器: 温度=%.1f, 湿度=%.1f, 光照=%d\r\n",
           device.temperature / 10.0, device.humidity / 10.0, device.lightLevel);
}

// ==================== 发送数据帧到ESP8266 ====================
void ESP8266_SendFrame(uint8_t cmd, uint8_t* data, uint8_t len)
{
    uint8_t frameLen = Protocol_BuildFrame(txBuffer, cmd, data, len);
    HAL_UART_Transmit(&huart2, txBuffer, frameLen, 100);
}

// ==================== LED控制 ====================
void SetLED(uint8_t state, uint8_t brightness)
{
    device.ledState = state;
    device.ledBrightness = brightness;

    if (state) {
        // 开启LED
        HAL_GPIO_WritePin(LED_PORT, LED_PIN, GPIO_PIN_SET);
        // 如果支持PWM调光，这里设置PWM占空比
        // __HAL_TIM_SET_COMPARE(&htim, TIM_CHANNEL_1, brightness * 10);
    } else {
        // 关闭LED
        HAL_GPIO_WritePin(LED_PORT, LED_PIN, GPIO_PIN_RESET);
    }
}

// ==================== 风扇控制 ====================
void SetFan(uint8_t state)
{
    device.fanState = state;
    HAL_GPIO_WritePin(FAN_PORT, FAN_PIN, state ? GPIO_PIN_SET : GPIO_PIN_RESET);
}

// ==================== GPIO初始化 ====================
void GPIO_Init(void)
{
    __HAL_RCC_GPIOB_CLK_ENABLE();

    GPIO_InitTypeDef GPIO_InitStruct = {0};

    // LED引脚
    GPIO_InitStruct.Pin = LED_PIN | FAN_PIN;
    GPIO_InitStruct.Mode = GPIO_MODE_OUTPUT_PP;
    GPIO_InitStruct.Pull = GPIO_NOPULL;
    GPIO_InitStruct.Speed = GPIO_SPEED_FREQ_LOW;
    HAL_GPIO_Init(GPIOB, &GPIO_InitStruct);

    // 默认关闭
    HAL_GPIO_WritePin(LED_PORT, LED_PIN, GPIO_PIN_RESET);
    HAL_GPIO_WritePin(FAN_PORT, FAN_PIN, GPIO_PIN_RESET);
}

// ==================== USART初始化 (需根据实际配置) ====================
void USART1_Init(void)
{
    // 调试串口初始化
    // ... (使用CubeMX生成)
}

void USART2_Init(void)
{
    // ESP8266通信串口初始化，波特率9600
    // ... (使用CubeMX生成)
}

void SystemClock_Config(void)
{
    // 系统时钟配置
    // ... (使用CubeMX生成)
}

// printf重定向
int fputc(int ch, FILE *f)
{
    HAL_UART_Transmit(&huart1, (uint8_t *)&ch, 1, 10);
    return ch;
}
