package com.bosch.mtprotocol.general.message.trace_data;

import com.bosch.mtprotocol.MtFrame;
import com.bosch.mtprotocol.MtFrameFactory;
import com.bosch.mtprotocol.MtMessage;
import com.bosch.mtprotocol.glm100C.MtFrameConstants;
import com.bosch.mtprotocol.glm100C.frame.MtRequestFrame;

/**
 * Factory for app request to command 46
 * Get Eeprom Trace Data
 *
 * Created by tos2si1
 */
public class TraceDataFrameFactory implements MtFrameFactory, MtFrameConstants {

    @Override
    public MtFrame createFrame(MtMessage message) {

        if(message instanceof TraceDataOutputMessage){
            TraceDataOutputMessage m = (TraceDataOutputMessage) message;

            MtRequestFrame frame = new MtRequestFrame(255);
            frame.setFrameMode(EN_FRAME_MODE_LONG_REQ_LONG_RESP);
            frame.setCommand((byte) 46);

            frame.pushUint16ToData((short) m.getOffsetRequestedTraceData());
            frame.pushUint16ToData((short) m.getSizeRequestedTraceData());

            return frame;
        }

        throw new IllegalArgumentException("Can't create MtFrame from " + message);
    }
}
