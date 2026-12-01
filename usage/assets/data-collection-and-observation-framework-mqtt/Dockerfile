FROM eclipse-mosquitto

RUN apk add --no-cache python3 py3-pip

# Create a virtual environment
RUN python3 -m venv /venv
ENV PATH="/venv/bin:$PATH"

# Install packages inside venv
RUN pip install --no-cache-dir paho-mqtt

COPY data-publisher.py /app/data-publisher.py
COPY mosquitto.conf /mosquitto/config/mosquitto.conf

CMD ["/bin/sh", "-c", "mosquitto -c /mosquitto/config/mosquitto.conf & python3 /app/data-publisher.py"]
EXPOSE 1883