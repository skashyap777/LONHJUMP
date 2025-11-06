package com.bosch.mtprotocol.general.message.trace_data;

import com.bosch.mtprotocol.MtMessage;

/**
 * Response message of generic command 46 (Get Eeprom Trace Data)
 * Contains 11 bytes like described below
 *
 * @author tos2si1
 */
public class TraceDataInputMessage implements MtMessage {

    private byte[] rawData;

    public byte[] getRawData() {
        return rawData;
    }

    public void setRawData(byte[] rawData) {
        this.rawData = rawData;
    }

    public String toString() {
        String result = "Raw Data Length = " + rawData.length + " Raw Data: ";
        StringBuilder bytes = new StringBuilder(rawData.length * 2);
        for(byte b: rawData)
            bytes.append(String.format("%02x", b));
        return result + bytes.toString();
    }
}
