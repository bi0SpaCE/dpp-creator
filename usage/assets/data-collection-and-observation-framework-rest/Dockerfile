FROM python:3.8-bullseye

RUN apt-get update -y && \
    apt-get install -y python3-pip python3-dev

WORKDIR /app

RUN pip3 install flask==2.3.0 Werkzeug==2.3.0 flask_api python-dateutil

COPY . /app

ENTRYPOINT [ "python3" ]

CMD [ "server.py" ]

EXPOSE 5001