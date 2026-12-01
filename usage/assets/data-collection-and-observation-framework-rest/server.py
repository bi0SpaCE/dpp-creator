from flask import Flask, request, jsonify
from dateutil import parser
from datetime import datetime, timedelta, timezone
import random

app = Flask(__name__)

# Hard-coded sensor registry, pre-filled from the live implementation.
# Only noriware sensors are kept, and only the fields needed by the
# /measurements endpoint: id, name, factory and properties.
FACTORY = "noriware"

SENSORS = [
    {
        "id": "ccbb574132504312b18febdc9a6455d4",
        "name": "zsk18-energy",
        "factory": FACTORY,
        "properties": [
            {"name": "a_voltage", "datatype": "float"},
            {"name": "a_current", "datatype": "float"},
            {"name": "a_act_power", "datatype": "float"},
            {"name": "a_aprt_power", "datatype": "float"},
            {"name": "a_pf", "datatype": "float"},
            {"name": "a_freq", "datatype": "float"},
            {"name": "b_voltage", "datatype": "float"},
            {"name": "b_current", "datatype": "float"},
            {"name": "b_act_power", "datatype": "float"},
            {"name": "b_aprt_power", "datatype": "float"},
            {"name": "b_pf", "datatype": "float"},
            {"name": "b_freq", "datatype": "float"},
            {"name": "c_voltage", "datatype": "float"},
            {"name": "c_current", "datatype": "float"},
            {"name": "c_act_power", "datatype": "float"},
            {"name": "c_aprt_power", "datatype": "float"},
            {"name": "c_pf", "datatype": "float"},
            {"name": "c_freq", "datatype": "float"},
            {"name": "total_current", "datatype": "float"},
            {"name": "total_act_power", "datatype": "float"},
            {"name": "total_aprt_power", "datatype": "float"},
        ],
    },
    {
        "id": "6c55c2da4ba5474b97f8323c1e03d9f5",
        "name": "zsk18-extruder",
        "factory": FACTORY,
        "properties": [
            {"name": "temperature_zone_1", "datatype": "float"},
            {"name": "temperature_zone_2", "datatype": "float"},
            {"name": "temperature_zone_3", "datatype": "float"},
            {"name": "temperature_zone_4", "datatype": "float"},
            {"name": "temperature_zone_5", "datatype": "float"},
            {"name": "temperature_zone_6", "datatype": "float"},
            {"name": "temperature_zone_7", "datatype": "float"},
            {"name": "melt_temperature", "datatype": "float"},
            {"name": "melt_pressure", "datatype": "float"},
            {"name": "screw_speed", "datatype": "float"},
            {"name": "torque_percent", "datatype": "float"},
            {"name": "torque_nm", "datatype": "float"},
        ],
    },
    {
        "id": "9345d5aa9ee54e4c9ad1a1c7a5d080df",
        "name": "zsk18-picomag",
        "factory": FACTORY,
        "properties": [
            {"name": "volumeflow", "datatype": "float"},
            {"name": "temperature", "datatype": "float"},
            {"name": "totalizer", "datatype": "float"},
            {"name": "conductivity", "datatype": "float"},
        ],
    },
]

SENSORS_BY_ID = {s["id"]: s for s in SENSORS}

# Value generation ranges per property name. Keys are matched case-insensitively
# against the property name; anything not listed falls back to a generic range.
RANGES = {
    "ph_value": (0.0, 14.0),
    "pH_value": (0.0, 14.0),
    "waterflow_value": (0.0, 20.0),
    "temperature_value": (-10.0, 40.0),
    "temperature": (-10.0, 40.0),
    "temperature_zone_1": (150.0, 250.0),
    "temperature_zone_2": (150.0, 250.0),
    "temperature_zone_3": (150.0, 250.0),
    "temperature_zone_4": (150.0, 250.0),
    "temperature_zone_5": (150.0, 250.0),
    "temperature_zone_6": (150.0, 250.0),
    "temperature_zone_7": (150.0, 250.0),
    "melt_temperature": (180.0, 260.0),
    "melt_pressure": (0.0, 200.0),
    "screw_speed": (0.0, 1200.0),
    "torque_percent": (0.0, 100.0),
    "torque_nm": (0.0, 50.0),
    "volumeflow": (0.0, 30.0),
    "totalizer": (0.0, 1000.0),
    "conductivity": (0.0, 1000.0),
    "total_energy_value": (0.0, 100000.0),
    "partial_energy_value": (0.0, 1000.0),
    "Power_value": (0.0, 100.0),
    "power": (0.0, 100.0),
    "voltage_value": (200.0, 240.0),
    "voltage": (200.0, 240.0),
    "current_value": (0.0, 50.0),
    "current": (0.0, 50.0),
    "frequency": (49.0, 51.0),
    "a_voltage": (200.0, 240.0),
    "b_voltage": (200.0, 240.0),
    "c_voltage": (200.0, 240.0),
    "a_current": (0.0, 50.0),
    "b_current": (0.0, 50.0),
    "c_current": (0.0, 50.0),
    "total_current": (0.0, 150.0),
    "a_act_power": (0.0, 5000.0),
    "b_act_power": (0.0, 5000.0),
    "c_act_power": (0.0, 5000.0),
    "total_act_power": (0.0, 15000.0),
    "a_aprt_power": (0.0, 5000.0),
    "b_aprt_power": (0.0, 5000.0),
    "c_aprt_power": (0.0, 5000.0),
    "total_aprt_power": (0.0, 15000.0),
    "a_pf": (0.0, 1.0),
    "b_pf": (0.0, 1.0),
    "c_pf": (0.0, 1.0),
    "a_freq": (49.0, 51.0),
    "b_freq": (49.0, 51.0),
    "c_freq": (49.0, 51.0),
}

GENERIC_RANGE = (0.0, 100.0)

# Sample values for string-typed properties.
STRING_VALUES = {
    "process": ["running", "idle", "standby", "cleaning", "fault"],
}

DEFAULT_PRODUCT = "unknown"

# Number of points per response, must be >= 2 (mirrors the original mock).
NUM_POINTS_PER_RESPONSE = 3


def _parse_time(value, default=None):
    if value is None:
        return default
    dt = parser.isoparse(value)
    if dt.tzinfo is None:
        dt = dt.replace(tzinfo=timezone.utc)
    return dt


def _generate_value(prop):
    datatype = prop.get("datatype", "float")
    name = prop.get("name", "")
    if datatype == "bool":
        return random.choice([True, False])
    if datatype == "string":
        choices = STRING_VALUES.get(name)
        if choices:
            return random.choice(choices)
        return "value"
    if datatype == "int":
        lo, hi = RANGES.get(name, GENERIC_RANGE)
        return random.randint(int(lo), int(hi))
    lo, hi = RANGES.get(name, GENERIC_RANGE)
    return round(random.uniform(lo, hi), 2)


@app.route('/api/v1/sensors/<sensor_id>/measurements')
def measurements(sensor_id):
    sensor = SENSORS_BY_ID.get(sensor_id)
    if sensor is None:
        return jsonify({"detail": "Sensor not found"}), 404

    start_str = request.args.get('start')
    end_str = request.args.get('end')
    property_names = request.args.getlist('property')

    if start_str is None:
        return jsonify({"detail": "start is required"}), 422

    start_time = _parse_time(start_str)
    end_time = _parse_time(end_str, default=datetime.now(timezone.utc))

    if end_time <= start_time:
        return jsonify({"detail": "end must be after start"}), 422

    # Select properties: explicit list, or all of the sensor's properties.
    if property_names:
        selected = [p for p in sensor["properties"] if p["name"] in property_names]
    else:
        selected = sensor["properties"]

    # Generate a fixed number of equally spaced points across the window.
    total_seconds = (end_time - start_time).total_seconds()
    interval = total_seconds / (NUM_POINTS_PER_RESPONSE - 1)
    times = [start_time + timedelta(seconds=interval * i) for i in range(NUM_POINTS_PER_RESPONSE)]

    measurements_out = []
    for t in times:
        for prop in selected:
            measurements_out.append({
                "time": t.isoformat(),
                "property": prop["name"],
                "value": _generate_value(prop),
                "product": DEFAULT_PRODUCT,
            })

    return jsonify({
        "sensorId": sensor["id"],
        "sensor": sensor["name"],
        "factory": FACTORY,
        "start": start_time.isoformat(),
        "end": end_time.isoformat(),
        "properties": [p["name"] for p in selected],
        "count": len(measurements_out),
        "truncated": False,
        "nextStart": None,
        "measurements": measurements_out,
    })


@app.route('/health')
def health():
    return jsonify({"status": "ok"})


if __name__ == '__main__':
    app.run(host='0.0.0.0', port=5001, debug=True)
