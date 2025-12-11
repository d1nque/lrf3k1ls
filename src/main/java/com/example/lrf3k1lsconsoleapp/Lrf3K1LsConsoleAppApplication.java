package com.example.lrf3k1lsconsoleapp;

import com.fazecast.jSerialComm.SerialPort;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.util.Scanner;

//Test
@SpringBootApplication
public class Lrf3K1LsConsoleAppApplication {
    // Поточна адреса пристрою
    static int deviceAddress = 0x10; // це значення за замовчуванням
    static SerialPort port;

    // Коди команд
    static final byte CMD_READ_STATUS = (byte) 0x80;
    static final byte CMD_READ_RESULT = (byte) 0x81;
    static final byte CMD_START_RANGING = (byte) 0x83;
    static final byte CMD_STOP_RANGING = (byte) 0x84;
    static final byte CMD_SET_PARAM = (byte) 0x9E;
    static final byte CMD_READ_PARAM = (byte) 0xBE;
    static final byte CMD_COMM_TEST = (byte) 0xC0;
    static final byte CMD_READ_FIRMWARE = (byte) 0xC1;
    // Коди кадрів-відповідей
    static final byte RSP_ACK = 0x60;  // Simple response frame (ACK):contentReference[oaicite:61]{index=61}
    static final byte RSP_DATA = 0x01;  // Range data frame (measurement result):contentReference[oaicite:62]{index=62}
    static final byte RSP_STATUS = 0x20;  // Status frame:contentReference[oaicite:63]{index=63}
    static final byte RSP_PARAM = 0x21;  // Communication parameters frame:contentReference[oaicite:64]{index=64}
    static final byte RSP_ERROR = (byte) 0xE0; // Error frame:contentReference[oaicite:65]{index=65}

    public static void main(String[] args) {
        String portName = "/dev/ttyUSB1";  // змініть відповідно до вашої системи
        if (args.length > 0) {
            portName = args[0];
        }
        port = SerialPort.getCommPort(portName);
        if (!port.openPort()) {
            System.err.println("Не вдалося відкрити порт: " + portName);
            return;
        }
        // параметри: 19200 бод, 8N1, без парітету
        port.setComPortParameters(19200, 8, SerialPort.ONE_STOP_BIT, SerialPort.NO_PARITY);
        port.setComPortTimeouts(SerialPort.TIMEOUT_READ_BLOCKING, 500, 500);
        System.out.println("Порт " + portName + " відкрито успішно (19200 8N1).");

        Scanner scanner = new Scanner(System.in);

        boolean running = true;
        while (running) {
            System.out.println("\n---- LRF3K1LS Menu ----");
            System.out.println("1. Communication Test");
            System.out.println("2. Start Ranging");
            System.out.println("3. Stop Ranging");
            System.out.println("4. Read Status");
            System.out.println("5. Read Measurement Result");
            System.out.println("6. Change Baud rate");
            System.out.println("7. Change Device Address");
            System.out.println("8. Change Result Export Mode");
            System.out.println("9. Change UART IO Voltage");
            System.out.println("10. Read Current Settings");
            System.out.println("11. Read Firmware Version");
            System.out.println("0. Exit");
            System.out.print("Виберіть опцію: ");
            int choice;
            try {
                choice = Integer.parseInt(scanner.nextLine().trim());
            } catch (NumberFormatException e) {
                continue;
            }

            switch (choice) {
                case 0:
                    running = false;
                    System.out.println("Вихід з програми.");
                    break;
                case 1:  // Communication Test
                    sendCommand(CMD_COMM_TEST, null);
                    break;
                case 2:  // Start Ranging
                    boolean continuous = askYesNo(scanner, "Continuous mode (y/n)? ");
                    boolean fog = askYesNo(scanner, "Fog mode (y/n)? ");
                    boolean yard = askYesNo(scanner, "Yards unit instead of meters (y/n)? ");
                    System.out.print("Select working mode (0 = distance, 1 = speed, 2 = small target): ");
                    int mode = 0;
                    try {
                        mode = Integer.parseInt(scanner.nextLine().trim());
                    } catch (NumberFormatException e) {
                        /* якщо введено некоректно, приймемо 0 */
                    }
                    if (mode < 0 || mode > 2) mode = 0;
                    byte paramByte = 0;
                    if (continuous) paramByte |= 0x40;  // D6
                    if (fog) paramByte |= 0x20;  // D5
                    if (yard) paramByte |= 0x10;  // D4
                    paramByte |= (byte) (mode & 0x0F);   // D3-D0
                    sendCommand(CMD_START_RANGING, new byte[]{paramByte});
                    break;
                case 3:  // Stop Ranging
                    sendCommand(CMD_STOP_RANGING, null);
                    break;
                case 4:  // Read Status
                    sendCommand(CMD_READ_STATUS, null);
                    break;
                case 5:  // Read Measuring Result
                    sendCommand(CMD_READ_RESULT, null);
                    break;
                case 6:  // Change Baud rate
                    System.out.print("Enter new baud rate (1200, 2400, 4800, 9600, or 19200): ");
                    int baud = 0;
                    try {
                        baud = Integer.parseInt(scanner.nextLine().trim());
                    } catch (NumberFormatException e) {
                        System.out.println("Неправильне значення.");
                        break;
                    }
                    byte baudCode;
                    switch (baud) {
                        case 1200:
                            baudCode = 0x00;
                            break;
                        case 2400:
                            baudCode = 0x01;
                            break;
                        case 4800:
                            baudCode = 0x02;
                            break;
                        case 9600:
                            baudCode = 0x03;
                            break;
                        case 19200:
                            baudCode = 0x04;
                            break;
                        default:
                            System.out.println("Непідтримувана швидкість.");
                            continue;
                    }
                    // Set Baudrate
                    byte[] baudParams = {(byte) 0x90, 0x00, 0x00, baudCode};
                    sendCommand(CMD_SET_PARAM, baudParams);
                    break;
                case 7:  // Change Device Address
                    System.out.print("Enter new device address (1-255): ");
                    int newAddr = 0;
                    try {
                        newAddr = Integer.parseInt(scanner.nextLine().trim());
                    } catch (NumberFormatException e) {
                        System.out.println("Неправильне значення.");
                        break;
                    }
                    if (newAddr < 1 || newAddr > 255) {
                        System.out.println("Адреса повинна бути 1–255.");
                        break;
                    }
                    byte[] addrParams = {(byte) 0x91, 0x00, 0x00, (byte) newAddr};
                    sendCommand(CMD_SET_PARAM, addrParams);
                    // фактично адреса зміниться після рестарту модуля.
                    break;
                case 8:  // Change Result Export Mode
                    System.out.print("Enter export mode (0 = Query, 1 = Automatic): ");
                    int expMode = 0;
                    try {
                        expMode = Integer.parseInt(scanner.nextLine().trim());
                    } catch (NumberFormatException e) {
                        System.out.println("Неправильне значення.");
                        break;
                    }
                    if (expMode != 0 && expMode != 1) {
                        System.out.println("Режим має бути 0 або 1.");
                        break;
                    }
                    byte[] modeParams = {(byte) 0x92, 0x00, 0x00, (byte) expMode};
                    sendCommand(CMD_SET_PARAM, modeParams);
                    break;
                case 9:  // Change UART IO Voltage
                    System.out.print("Enter UART IO voltage value (72-199, e.g. 132 for 3.3V): ");
                    int voltVal = 0;
                    try {
                        voltVal = Integer.parseInt(scanner.nextLine().trim());
                    } catch (NumberFormatException e) {
                        System.out.println("Неправильне значення.");
                        break;
                    }
                    if (voltVal < 72 || voltVal > 199) {
                        System.out.println("Значення поза діапазоном 72-199.");
                        break;
                    }
                    byte[] voltParams = {(byte) 0x93, 0x00, 0x00, (byte) voltVal};
                    sendCommand(CMD_SET_PARAM, voltParams);
                    break;
                case 10: // Read Current Settings
                    // команда 0xBE з параметром 0x91
                    sendCommand(CMD_READ_PARAM, new byte[]{(byte) 0x91});
                    break;
                case 11: // Read Firmware Version
                    sendCommand(CMD_READ_FIRMWARE, null);
                    break;
                default:
                    System.out.println("Невідома опція. Спробуйте ще раз.");
            }
        }

        port.closePort();
        scanner.close();
    }

    // Допоміжна функція для запиту
    static boolean askYesNo(Scanner sc, String prompt) {
        System.out.print(prompt);
        String input = sc.nextLine().trim().toLowerCase();
        return input.startsWith("y");
    }

    // Функція відправки команди та очікування відповіді
    static void sendCommand(byte command, byte[] params) {
        byte addr = (byte) deviceAddress;
        // Формуємо масив байтів для відправлення
        int paramLen = (params == null ? 0 : params.length);
        int frameLen = 1 + 1 + paramLen + 1;  // address + command + params + checksum
        byte[] frame = new byte[frameLen];
        frame[0] = addr;
        frame[1] = command;
        if (params != null && paramLen > 0) {
            System.arraycopy(params, 0, frame, 2, paramLen);
        }
        // Обчислення контрольної суми
        int sum = command & 0xFF;
        for (int i = 0; i < paramLen; i++) {
            sum += params[i] & 0xFF;
        }
        int checksum = (0x100 - (sum & 0xFF)) & 0xFF;
        frame[frameLen - 1] = (byte) checksum;
        // Надсилаємо пакет
        port.writeBytes(frame, frame.length);
        System.out.println("Sent: " + bytesToHex(frame));
        // Читаємо відповідь
        byte[] respBuffer = new byte[64];
        int numRead = port.readBytes(respBuffer, respBuffer.length);
        if (numRead > 0) {
            byte[] resp = new byte[numRead];
            System.arraycopy(respBuffer, 0, resp, 0, numRead);
            System.out.println("Received: " + bytesToHex(resp));
            // Парсимо і обробляємо відповідь
            parseResponse(resp);
        } else {
            System.out.println("No response received (timeout).");
        }
    }

    // Обробка отриманого кадру від пристрою
    static void parseResponse(byte[] resp) {
        if (resp.length < 2) {
            System.out.println("Неповна або відсутня відповідь.");
            return;
        }
        byte respCmd = resp[1];
        if (respCmd == RSP_ACK) {
            // Простий кадр відповіді
            System.out.println("ACK від пристрою: команда виконана успішно.");
        } else if (respCmd == RSP_ERROR) {
            // Кадр помилки
            String errorMsg = "Помилка: ";
            if (resp.length >= 4) {  // 0: addr, 1: 0xE0, 2: error byte, 3: checksum
                byte errByte = resp[2];
                if ((errByte & 0x04) != 0) errorMsg += "помилка параметрів зв'язку";
                if ((errByte & 0x02) != 0) errorMsg += "нерозпізнана команда";
                if ((errByte & 0x01) != 0) errorMsg += "помилка контрольної суми";
                if ((errByte & 0x07) == 0) errorMsg += "невідома помилка";
            } else {
                errorMsg += "невідомо (кадр занадто короткий)";
            }
            System.out.println(errorMsg);
        } else if (respCmd == RSP_STATUS) {
            // Кадр статусу (0x20)
            if (resp.length >= 4) {
                byte status = resp[2];
                boolean busy = (status & 0x80) != 0;
                boolean error = (status & 0x40) != 0;
                boolean tiltOn = (status & 0x02) != 0;
                boolean tiltError = (status & 0x01) != 0;
                System.out.println("Status: " + (busy ? "Busy" : "Idle") +
                        ", " + (error ? "Error" : "No Error") +
                        ", Tilt sensor " + (tiltOn ? "ON" : "OFF") +
                        (tiltOn ? (tiltError ? " (Error)" : " (OK)") : ""));
            } else {
                System.out.println("Неповні дані статусу.");
            }
        } else if (respCmd == RSP_DATA) {
            // Кадр з даними вимірювання - дистанція або швидкість
            if (resp.length >= 5) {
                byte b1 = resp[2];
                boolean distInvalid = (b1 & 0x80) != 0;
                boolean angleInvalid = (b1 & 0x40) != 0;
                boolean highRes = (b1 & 0x20) != 0;
                boolean unitYard = (b1 & 0x10) != 0;
                int mode = b1 & 0x0F;
                if (mode == 1) {
                    // Режим швидкості
                    if (resp.length >= 6) {
                        // значення швидкості
                        int speedRaw = ((resp[3] & 0xFF) << 8) | (resp[4] & 0xFF);
                        double speed = speedRaw / 10.0;  // LSB = 0.1 km/h
                        System.out.printf("Speed = %.1f km/h%n", speed);
                    } else {
                        System.out.println("Дані швидкості неповні.");
                    }
                } else {
                    // Режим дистанції - звичайний або small target
                    if (resp.length >= 6) {
                        if (!distInvalid) {
                            // Обчислення дистанції
                            int distRaw = ((resp[3] & 0xFF) << 8) | (resp[4] & 0xFF);
                            double distance;
                            if (highRes) {
                                distance = distRaw / 10.0;  // LSB = 0.1
                            } else {
                                distance = distRaw / 2.0;   // LSB = 0.5
                            }
                            String unit = unitYard ? "yards" : "meters";
                            System.out.printf("Distance = %.1f %s%n", distance, unit);
                        } else {
                            // Кабзда дистанція – перевіряємо код причини
                            byte code = resp[3];
                            if (code == (byte) 0x80) {
                                System.out.println("Distance result not available (no target)");
                            } else if (code == (byte) 0x81) {
                                System.out.println("Distance result error (system error)");
                            } else {
                                System.out.println("Distance invalid (code 0x" + String.format("%02X", code) + ")");
                            }
                        }
                        // Якщо був переданий кут і режим не Speed
                        if (!angleInvalid && resp.length >= 7) {
                            byte angleByte = resp[5];
                            int angleDeg = angleByte;
                            System.out.println("Angle = " + angleDeg + " degrees");
                        } else {
                            System.out.println("Angle: N/A");
                        }
                    } else {
                        System.out.println("Дані дистанції неповні.");
                    }
                }
            } else {
                System.out.println("Frame too short for data.");
            }
        } else if (respCmd == RSP_PARAM) {
            // Кадр з параметрами зв'язку - відповідь на 0xBE 0x91
            if (resp.length >= 6) {
                int addr = resp[2] & 0xFF;
                byte b2 = resp[3];
                byte ioVolt = resp[4];
                int baudSetting = b2 & 0x0F;       // D3-D0
                int exportMode = (b2 >> 4) & 0x01; // D4

                String baudStr;
                switch (baudSetting) {
                    case 0:
                        baudStr = "1200";
                        break;
                    case 1:
                        baudStr = "2400";
                        break;
                    case 2:
                        baudStr = "4800";
                        break;
                    case 3:
                        baudStr = "9600";
                        break;
                    case 4:
                        baudStr = "19200";
                        break;
                    default:
                        baudStr = "Unknown";
                        break;
                }
                String exportStr = (exportMode == 0 ? "Query" : "Automatic");
                double voltage = (ioVolt & 0xFF) * 0.025;
                System.out.printf("Current Settings: Address = 0x%02X (%d), Baud = %s bps, Mode = %s, IO Voltage = %.2f V%n",
                        addr, addr, baudStr, exportStr, voltage);
            } else {
                System.out.println("Неповні дані параметрів.");
            }
        } else if (respCmd == 0x61) {
            // Кадр версії прошивки (0x61)
            if (resp.length >= 5) {
                byte verMajorBCD = resp[2];
                byte verMinorBCD = resp[3];
                // BCD у десяткові числа
                int verMajor = ((verMajorBCD >> 4) & 0xF) * 10 + (verMajorBCD & 0xF);
                int verMinor = ((verMinorBCD >> 4) & 0xF) * 10 + (verMinorBCD & 0xF);
                System.out.printf("Firmware Version: V%d.%02d%n", verMajor, verMinor);
            } else {
                System.out.println("Неповні дані версії.");
            }
        } else {
            System.out.println("Received unknown response code: 0x" + String.format("%02X", respCmd));
        }
    }

    // байти в рядок Hex
    static String bytesToHex(byte[] data) {
        StringBuilder sb = new StringBuilder();
        for (byte b : data) {
            sb.append(String.format("%02X ", b));
        }
        return sb.toString().trim();
    }
}
