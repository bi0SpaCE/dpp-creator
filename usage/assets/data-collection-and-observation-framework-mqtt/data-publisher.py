import paho.mqtt.client as mqtt
import time
import random
import json

broker_address = "localhost"
port = 1883

# Same noriware sensors as the REST mock server.
SENSORS = [
    {
        "id": "ccbb574132504312b18febdc9a6455d4",
        "name": "zsk18-energy",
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
        "properties": [
            {"name": "volumeflow", "datatype": "float"},
            {"name": "temperature", "datatype": "float"},
            {"name": "totalizer", "datatype": "float"},
            {"name": "conductivity", "datatype": "float"},
        ],
    },
]

# Value generation ranges per property name, matching the REST mock server.
RANGES = {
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


def generate_value(prop):
    datatype = prop.get("datatype", "float")
    name = prop.get("name", "")
    if datatype == "bool":
        return random.choice([True, False])
    if datatype == "string":
        return "value"
    if datatype == "int":
        lo, hi = RANGES.get(name, GENERIC_RANGE)
        return random.randint(int(lo), int(hi))
    lo, hi = RANGES.get(name, GENERIC_RANGE)
    return round(random.uniform(lo, hi), 2)


def build_message(sensor):
    message = {}
    for prop in sensor["properties"]:
        message[prop["name"]] = generate_value(prop)
    return message


client = mqtt.Client()
client.connect(broker_address, port)

try:
    while True:
        for sensor in SENSORS:
            payload = json.dumps(build_message(sensor))
            client.publish("sensors/" + sensor["id"], payload)
        time.sleep(1)
except KeyboardInterrupt:
    pass
finally:
    client.disconnect()
