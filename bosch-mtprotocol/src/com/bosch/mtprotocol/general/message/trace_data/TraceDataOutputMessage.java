package com.bosch.mtprotocol.general.message.trace_data;

import com.bosch.mtprotocol.MtMessage;

/**
 * Request message of generic command 46 (Get Eeprom Trace Data)
 * Contains 4 bytes like described below
 *
 * TraceDataOutputMessage[size = 4]
 *
 * TraceDataOutputMessage[0,1] = Offset of requested data (uint16)
 * TraceDataOutputMessage[2,3] = Size of requested payload (uint16)
 *
 * @author tos2si1
 */
public class TraceDataOutputMessage implements MtMessage {

    private int offsetRequestedTraceData;
    private int sizeRequestedTraceData;

    public int getOffsetRequestedTraceData() {
        return offsetRequestedTraceData;
    }

    public void setOffsetRequestedTraceData(int offsetRequestedTraceData) {
        this.offsetRequestedTraceData = offsetRequestedTraceData;
    }

    public int getSizeRequestedTraceData() {
        return sizeRequestedTraceData;
    }

    public void setSizeRequestedTraceData(int sizeRequestedTraceData) {
        this.sizeRequestedTraceData = sizeRequestedTraceData;
    }
}
