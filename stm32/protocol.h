/**
 * STM32 与 ESP8266 通信协议定义
 *
 * 帧格式:
 * +------+------+------+------+----------+------+------+------+
 * | 0xAA | 0x55 | LEN  | CMD  | DATA...  | CHK  | 0x0D | 0x0A |
 * +------+------+------+------+----------+------+------+------+
 *   帧头1  帧头2  长度   命令    数据      校验   帧尾1  帧尾2
 *
 * LEN = CMD(1字节) + DATA(N字节) 的总长度
 * CHK = LEN ^ CMD ^ DATA[0] ^ DATA[1] ^ ... (异或校验)
 */

#ifndef __PROTOCOL_H
#define __PROTOCOL_H

#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

// ==================== 帧定义 ====================
#define FRAME_HEAD_1        0xAA
#define FRAME_HEAD_2        0x55
#define FRAME_TAIL_1        0x0D
#define FRAME_TAIL_2        0x0A

#define FRAME_MAX_LEN       64      // 最大帧长度
#define FRAME_MIN_LEN       7       // 最小帧长度 (头2+长1+命令1+校验1+尾2)

// ==================== 命令定义 ====================

// STM32 → ESP8266 (上报类命令: 0x01-0x7F)
#define CMD_REPORT_LED_STATUS       0x01    // 上报LED状态
#define CMD_REPORT_SENSOR_DATA      0x02    // 上报传感器数据
#define CMD_REPORT_DEVICE_STATUS    0x03    // 上报设备状态
#define CMD_HEARTBEAT               0x04    // 心跳响应
#define CMD_REPORT_ALARM            0x05    // 上报报警信息

// ESP8266 → STM32 (控制类命令: 0x81-0xFF)
#define CMD_SET_LED                 0x81    // 设置LED
#define CMD_SET_BRIGHTNESS          0x82    // 设置亮度
#define CMD_SET_FAN                 0x83    // 设置风扇
#define CMD_SET_MOTOR               0x84    // 设置电机
#define CMD_QUERY_STATUS            0x85    // 查询状态
#define CMD_SET_ALARM_THRESHOLD     0x86    // 设置报警阈值

// ==================== 数据结构定义 ====================

// LED状态上报 (CMD_REPORT_LED_STATUS)
typedef struct {
    uint8_t state;          // 0=关, 1=开
    uint8_t brightness;     // 亮度 0-100
} LedStatusData;

// 传感器数据上报 (CMD_REPORT_SENSOR_DATA)
typedef struct {
    int16_t temperature;    // 温度 * 10 (如 25.6°C = 256)
    int16_t humidity;       // 湿度 * 10 (如 65.0% = 650)
    uint16_t lightLevel;    // 光照强度 0-65535
} SensorData;

// 设备状态上报 (CMD_REPORT_DEVICE_STATUS)
typedef struct {
    uint8_t ledState;       // LED状态
    uint8_t ledBrightness;  // LED亮度
    uint8_t fanState;       // 风扇状态
    uint8_t motionDetected; // 人体感应
} DeviceStatusData;

// LED控制命令 (CMD_SET_LED)
typedef struct {
    uint8_t state;          // 0=关, 1=开
    uint8_t brightness;     // 亮度 0-100
} LedControlCmd;

// 风扇控制命令 (CMD_SET_FAN)
typedef struct {
    uint8_t state;          // 0=关, 1=开
} FanControlCmd;

// 电机控制命令 (CMD_SET_MOTOR)
typedef struct {
    uint8_t state;          // 0=关, 1=开
    uint8_t speed;          // 速度 0-100
} MotorControlCmd;

// ==================== 接收状态机 ====================
typedef enum {
    RX_STATE_IDLE = 0,      // 等待帧头1
    RX_STATE_HEAD2,         // 等待帧头2
    RX_STATE_LENGTH,        // 接收长度
    RX_STATE_DATA,          // 接收数据
    RX_STATE_CHECK,         // 接收校验
    RX_STATE_TAIL1,         // 等待帧尾1
    RX_STATE_TAIL2          // 等待帧尾2
} RxState;

// ==================== 协议处理结构体 ====================
typedef struct {
    uint8_t rxBuffer[FRAME_MAX_LEN];
    uint8_t rxIndex;
    uint8_t rxLength;
    RxState rxState;
} ProtocolHandler;

// ==================== 函数声明 ====================

/**
 * 初始化协议处理器
 */
void Protocol_Init(ProtocolHandler* handler);

/**
 * 处理接收到的字节
 * @param handler 协议处理器
 * @param byte 接收到的字节
 * @return 1=收到完整帧, 0=未完成
 */
uint8_t Protocol_ProcessByte(ProtocolHandler* handler, uint8_t byte);

/**
 * 获取接收到的命令
 */
uint8_t Protocol_GetCommand(ProtocolHandler* handler);

/**
 * 获取接收到的数据
 */
uint8_t* Protocol_GetData(ProtocolHandler* handler);

/**
 * 获取数据长度
 */
uint8_t Protocol_GetDataLength(ProtocolHandler* handler);

/**
 * 构建发送帧
 * @param buffer 输出缓冲区
 * @param cmd 命令
 * @param data 数据
 * @param dataLen 数据长度
 * @return 帧总长度
 */
uint8_t Protocol_BuildFrame(uint8_t* buffer, uint8_t cmd, uint8_t* data, uint8_t dataLen);

/**
 * 计算校验和
 */
uint8_t Protocol_CalcChecksum(uint8_t* data, uint8_t len);

#ifdef __cplusplus
}
#endif

#endif /* __PROTOCOL_H */
