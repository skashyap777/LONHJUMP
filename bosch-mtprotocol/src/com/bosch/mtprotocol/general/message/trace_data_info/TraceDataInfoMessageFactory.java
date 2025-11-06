package com.bosch.mtprotocol.general.message.trace_data_info;

import com.bosch.mtprotocol.MtFrame;
import com.bosch.mtprotocol.MtMessage;
import com.bosch.mtprotocol.MtMessageFactory;
import com.bosch.mtprotocol.glm100C.frame.MtBaseFrame;
import com.bosch.mtprotocol.util.CastUtil;

/**
 * Factory for parsing response message of general command 45 (Get Trace Data Info)
 * Refer also to MT Protocol documentation
 *
 * @author tos2si1
 */
public class TraceDataInfoMessageFactory implements MtMessageFactory {

    /* (non-Javadoc)
     * com.bosch.mtprotocolotocol.MtMessageFactory#createMecom.bosch.mtprotocolrotocol.MtFrame)
     */
    @Override
    public MtMessage createMessage(MtFrame frame) {
        if(frame instanceof MtBaseFrame){
            MtBaseFrame f = (MtBaseFrame) frame;
            f.reset();

            TraceDataInfoMessage message = new TraceDataInfoMessage();

            // byte 0, 1, 2
            message.setTraceDataVersionMain(CastUtil.uByteToInt(f.popUint8FromPayloadData()));
            message.setTraceDataVersionSub(CastUtil.uByteToInt(f.popUint8FromPayloadData()));
            message.setTraceDataVersionBug(CastUtil.uByteToInt(f.popUint8FromPayloadData()));

            // byte 3, 4
            message.setPayloadSize(f.popUint16FromPayloadData());

            // byte 5, 6
            message.setNrOfEraseCycles(f.popUint16FromPayloadData());

            // byte 7, 8, 9, 10
            message.setPayloadCrc32(f.popUint32FromPayloadData());

            return message;
        }

        throw new IllegalArgumentException("Can't create TraceDataInfoMessage from " + frame);
    }
}
