package com.bosch.glm100c.easy_connect;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import java.util.List;

public class MeasurementRecordAdapter extends ArrayAdapter<MeasurementActivity.MeasurementRecord> {

    private Context context;
    private List<MeasurementActivity.MeasurementRecord> records;
    private String currentUnit = "m"; // Default unit

    public MeasurementRecordAdapter(Context context, List<MeasurementActivity.MeasurementRecord> records) {
        super(context, 0, records);
        this.context = context;
        this.records = records;
    }
    
    public void setUnit(String unit) {
        this.currentUnit = unit;
        notifyDataSetChanged();
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        if (convertView == null) {
            convertView = LayoutInflater.from(context).inflate(android.R.layout.simple_list_item_2, parent, false);
        }

        MeasurementActivity.MeasurementRecord record = records.get(position);

        TextView text1 = convertView.findViewById(android.R.id.text1);
        TextView text2 = convertView.findViewById(android.R.id.text2);

        // Convert distance based on selected unit
        float displayValue;
        String formatString;
        
        switch (currentUnit) {
            case "cm":
                displayValue = record.distance * 100;
                formatString = "%.2f cm - Attempt %d";
                break;
            case "ft":
                displayValue = record.distance * 3.28084f;
                formatString = "%.3f ft - Attempt %d";
                break;
            case "m":
            default:
                displayValue = record.distance;
                formatString = "%.3f m - Attempt %d";
                break;
        }
        
        text1.setText(String.format(formatString, displayValue, record.attempt));
        text2.setText(record.timestamp);

        return convertView;
    }
}
