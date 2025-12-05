/**
 * STM32 与 ESP8266 通信协议实现
 */

#include "protocol.h"
#include <string.h>

/**
 * 初始化协议处理器
 */
void Protocol_Init(ProtocolHandler* handler)
{
    memset(handler->rxBuffer, 0, FRAME_MAX_LEN);
    handler->rxIndex = 0;
    handler->rxLength = 0;
    handler->rxState = RX_STATE_IDLE;
}

/**
 * 计算校验和 (异或校验)
 */
uint8_t Protocol_CalcChecksum(uint8_t* data, uint8_t len)
{
    uint8_t chk = 0;
    for (uint8_t i = 0; i < len; i++) {
        chk ^= data[i];
    }
    return chk;
}

/**
 * 处理接收到的字节 (状态机)
 * @return 1=收到完整有效帧, 0=未完成
 */
uint8_t Protocol_ProcessByte(ProtocolHandler* handler, uint8_t byte)
{
    switch (handler->rxState) {
        case RX_STATE_IDLE:
            if (byte == FRAME_HEAD_1) {
                handler->rxBuffer[0] = byte;
                handler->rxIndex = 1;
                handler->rxState = RX_STATE_HEAD2;
            }
            break;

        case RX_STATE_HEAD2:
            if (byte == FRAME_HEAD_2) {
                handler->rxBuffer[handler->rxIndex++] = byte;
                handler->rxState = RX_STATE_LENGTH;
            } else {
                handler->rxState = RX_STATE_IDLE;
            }
            break;

        case RX_STATE_LENGTH:
            handler->rxLength = byte;
            handler->rxBuffer[handler->rxIndex++] = byte;
            if (handler->rxLength > 0 && handler->rxLength < FRAME_MAX_LEN - 6) {
                handler->rxState = RX_STATE_DATA;
            } else {
                handler->rxState = RX_STATE_IDLE;
            }
            break;

        case RX_STATE_DATA:
            handler->rxBuffer[handler->rxIndex++] = byte;
            // 数据长度 = rxLength，已接收 = rxIndex - 3 (减去头2+长1)
            if (handler->rxIndex >= handler->rxLength + 3) {
                handler->rxState = RX_STATE_CHECK;
            }
            break;

        case RX_STATE_CHECK:
            handler->rxBuffer[handler->rxIndex++] = byte;
            handler->rxState = RX_STATE_TAIL1;
            break;

        case RX_STATE_TAIL1:
            if (byte == FRAME_TAIL_1) {
                handler->rxState = RX_STATE_TAIL2;
            } else {
                handler->rxState = RX_STATE_IDLE;
            }
            break;

        case RX_STATE_TAIL2:
            handler->rxState = RX_STATE_IDLE;
            if (byte == FRAME_TAIL_2) {
                // 校验
                uint8_t chk = Protocol_CalcChecksum(&handler->rxBuffer[2], handler->rxLength + 1);
                if (chk == handler->rxBuffer[handler->rxLength + 3]) {
                    return 1;  // 收到有效帧
                }
            }
            break;

        default:
            handler->rxState = RX_STATE_IDLE;
            break;
    }
    return 0;
}

/**
 * 获取接收到的命令
 */
uint8_t Protocol_GetCommand(ProtocolHandler* handler)
{
    return handler->rxBuffer[3];
}

/**
 * 获取接收到的数据指针
 */
uint8_t* Protocol_GetData(ProtocolHandler* handler)
{
    return &handler->rxBuffer[4];
}

/**
 * 获取数据长度 (不含命令字节)
 */
uint8_t Protocol_GetDataLength(ProtocolHandler* handler)
{
    return handler->rxLength > 0 ? handler->rxLength - 1 : 0;
}

/**
 * 构建发送帧
 * @param buffer 输出缓冲区 (至少 dataLen + 7 字节)
 * @param cmd 命令
 * @param data 数据 (可为NULL)
 * @param dataLen 数据长度
 * @return 帧总长度
 */
uint8_t Protocol_BuildFrame(uint8_t* buffer, uint8_t cmd, uint8_t* data, uint8_t dataLen)
{
    uint8_t idx = 0;

    // 帧头
    buffer[idx++] = FRAME_HEAD_1;
    buffer[idx++] = FRAME_HEAD_2;

    // 长度 (命令 + 数据)
    buffer[idx++] = dataLen + 1;

    // 命令
    buffer[idx++] = cmd;

    // 数据
    for (uint8_t i = 0; i < dataLen; i++) {
        buffer[idx++] = data[i];
    }

    // 校验 (从长度到数据)
    uint8_t chk = Protocol_CalcChecksum(&buffer[2], dataLen + 2);
    buffer[idx++] = chk;

    // 帧尾
    buffer[idx++] = FRAME_TAIL_1;
    buffer[idx++] = FRAME_TAIL_2;

    return idx;
}
