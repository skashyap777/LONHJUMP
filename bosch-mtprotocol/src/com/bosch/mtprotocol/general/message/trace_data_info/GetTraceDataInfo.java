package com.bosch.mtprotocol.general.message.trace_data_info;

import com.bosch.mtprotocol.glm100C.message.SimpleMessage;

/**
 * Request message to get trace data information
 * TraceDataInfoMessage should come as response
 *
 * This command is generic and applicable for all
 * devices using MT Protocol
 *
 * Refer also to MT Protocol documentation
 *
 * @author tos2si1
 */
public class GetTraceDataInfo extends SimpleMessage {

    public GetTraceDataInfo() {
        super((byte) 45);
    }

}
