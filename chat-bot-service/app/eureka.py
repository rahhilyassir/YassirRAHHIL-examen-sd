from __future__ import annotations

import asyncio
import logging
import socket
from urllib.parse import quote

import httpx

from .config import Settings

logger = logging.getLogger(__name__)

APP_NAME = "CHAT-BOT-SERVICE"


class EurekaRegistrar:
    """
    Small Eureka REST client for the Python service. Registration is best-effort and
    never blocks FastAPI startup; the gateway can route to the service once Eureka has
    accepted the instance.
    """

    def __init__(self, settings: Settings, *, client: httpx.AsyncClient | None = None):
        self._settings = settings
        self._client = client or httpx.AsyncClient(timeout=5.0)
        self._task: asyncio.Task[None] | None = None
        self._instance_id = f"{settings.service_host}:{settings.service_port}"

    @property
    def enabled(self) -> bool:
        return self._settings.eureka_enabled

    async def start(self) -> None:
        if not self.enabled or self._task is not None:
            return
        self._task = asyncio.create_task(self._run(), name="eureka-registrar")

    async def stop(self) -> None:
        if self._task is not None:
            self._task.cancel()
            try:
                await self._task
            except asyncio.CancelledError:
                pass
            self._task = None
            if self.enabled:
                await self._deregister()
        await self._client.aclose()

    async def _run(self) -> None:
        while True:
            try:
                await self._register()
                while True:
                    await asyncio.sleep(10)
                    await self._heartbeat()
            except asyncio.CancelledError:
                raise
            except Exception as exc:  # noqa: BLE001 - discovery is recoverable
                logger.warning("Eureka registration/heartbeat failed: %s", type(exc).__name__)
                await asyncio.sleep(5)

    async def _register(self) -> None:
        response = await self._client.post(
            f"{self._settings.eureka_server_url}apps/{APP_NAME}",
            json={"instance": self._instance()},
            headers={"Content-Type": "application/json", "Accept": "application/json"},
        )
        if response.status_code >= 300:
            raise RuntimeError(f"Eureka registration returned HTTP {response.status_code}")
        logger.info("Registered %s with Eureka as %s", APP_NAME, self._instance_id)

    async def _heartbeat(self) -> None:
        response = await self._client.put(
            f"{self._settings.eureka_server_url}apps/{APP_NAME}/{quote(self._instance_id, safe='')}"
        )
        if response.status_code == 404:
            logger.info("Eureka lost the instance; re-registering")
            await self._register()
        elif response.status_code >= 300:
            raise RuntimeError(f"Eureka heartbeat returned HTTP {response.status_code}")

    async def _deregister(self) -> None:
        try:
            await self._client.delete(
                f"{self._settings.eureka_server_url}apps/{APP_NAME}/"
                f"{quote(self._instance_id, safe='')}"
            )
        except httpx.RequestError:
            pass

    def _instance(self) -> dict:
        host = self._settings.service_host
        port = self._settings.service_port
        try:
            ip_address = socket.gethostbyname(host)
        except OSError:
            ip_address = host
        base_url = f"http://{host}:{port}"
        return {
            "instanceId": self._instance_id,
            "hostName": host,
            "app": APP_NAME,
            "ipAddr": ip_address,
            "status": "UP",
            "overriddenStatus": "UNKNOWN",
            "port": {"$": port, "@enabled": "true"},
            "securePort": {"$": 443, "@enabled": "false"},
            "countryId": 1,
            "dataCenterInfo": {
                "@class": "com.netflix.appinfo.InstanceInfo$DefaultDataCenterInfo",
                "name": "MyOwn",
            },
            "leaseInfo": {"renewalIntervalInSecs": 10, "durationInSecs": 30},
            "homePageUrl": f"{base_url}/",
            "statusPageUrl": f"{base_url}/health",
            "healthCheckUrl": f"{base_url}/health",
            "vipAddress": "chat-bot-service",
            "secureVipAddress": "chat-bot-service",
            "metadata": {"management.context-path": "/actuator"},
        }
