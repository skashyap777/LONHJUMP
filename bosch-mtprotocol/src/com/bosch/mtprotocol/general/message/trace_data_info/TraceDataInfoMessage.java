package com.bosch.mtprotocol.general.message.trace_data_info;

import com.bosch.mtprotocol.MtMessage;

/**
 * Response message of generic command 45 (Get Eeprom Trace Data Info)
 * Contains 11 bytes like described below
 *
 * TraceDataInfoMessage[size = 11]
 *
 * TraceDataInfoMessage[0,1,2] = Trace data version (see below)
 * TraceDataInfoMessage[3,4] = Size of payload (uint16)
 * TraceDataInfoMessage[5,6] = Number of erase cycles (uint16)
 * TraceDataInfoMessage[7,8,9,10] = Crc32 of complete payload
 *
 * Trace data version are 3 byte in decimal format, where byte1=main,
 * byte2=sub, byte3=bug,
 * Hint: 0xFF.FF.FF is invalid version.
 *
 * @author tos2si1
 */
public class TraceDataInfoMessage implements MtMessage {

    private int traceDataVersionMain;
    private int traceDataVersionSub;
    private int traceDataVersionBug;
    private int payloadSize;
    private int nrOfEraseCycles;
    private int payloadCrc32;

    public int getTraceDataVersionMain() {
        return traceDataVersionMain;
    }

    public void setTraceDataVersionMain(int traceDataVersionMain) {
        this.traceDataVersionMain = traceDataVersionMain;
    }

    public int getTraceDataVersionSub() {
        return traceDataVersionSub;
    }

    public void setTraceDataVersionSub(int traceDataVersionSub) {
        this.traceDataVersionSub = traceDataVersionSub;
    }

    public int getTraceDataVersionBug() {
        return traceDataVersionBug;
    }

    public void setTraceDataVersionBug(int traceDataVersionBug) {
        this.traceDataVersionBug = traceDataVersionBug;
    }

    public int getPayloadSize() {
        return payloadSize;
    }

    public void setPayloadSize(int payloadSize) {
        this.payloadSize = payloadSize;
    }

    public int getNrOfEraseCycles() {
        return nrOfEraseCycles;
    }

    public void setNrOfEraseCycles(int nrOfEraseCycles) {
        this.nrOfEraseCycles = nrOfEraseCycles;
    }

    public int getPayloadCrc32() {
        return payloadCrc32;
    }

    public void setPayloadCrc32(int payloadCrc32) {
        this.payloadCrc32 = payloadCrc32;
    }

    public String toString() {
        return "Trace Data Version = " + traceDataVersionMain + "." + traceDataVersionSub + "." + traceDataVersionBug
                + "; Payload Size = " + payloadSize + "; Number of Erase Cycles = " + nrOfEraseCycles
                + "; CRC 32 of Complete Payload = " + payloadCrc32;
    }
}
