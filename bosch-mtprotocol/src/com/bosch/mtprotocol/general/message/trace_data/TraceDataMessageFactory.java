package com.bosch.mtprotocol.general.message.trace_data;

import com.bosch.mtprotocol.MtFrame;
import com.bosch.mtprotocol.MtMessage;
import com.bosch.mtprotocol.MtMessageFactory;
import com.bosch.mtprotocol.glm100C.frame.MtBaseFrame;

/**
 * Factory for device response to command 46
 * Get Eeprom Trace Data
 *
 * Created by tos2si1
 */
public class TraceDataMessageFactory implements MtMessageFactory {

    @Override
    public MtMessage createMessage(MtFrame frame) {

        if(frame instanceof MtBaseFrame){
            MtBaseFrame f = (MtBaseFrame) frame;
            //f.reset(); // Remark: do not reset the frame for this message, as raw data is necessary.

            return createTraceDataInputMessage(f);
        }

        throw new IllegalArgumentException("Can't create TraceDataInputMessage from " + frame);
    }

    public TraceDataInputMessage createTraceDataInputMessage(MtBaseFrame f) {

        TraceDataInputMessage message = new TraceDataInputMessage();

        message.setRawData(f.getPayloadData());

        return message;
    }
}
