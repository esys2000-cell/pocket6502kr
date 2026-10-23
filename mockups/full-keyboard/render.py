"""Renders the Full keyboard mockup's states to PNG: python3 render.py"""
import asyncio
from pathlib import Path
from playwright.async_api import async_playwright

HERE = Path(__file__).parent
STATES = ["shown", "slider", "hidden"]


async def main():
    async with async_playwright() as p:
        browser = await p.chromium.launch()
        page = await browser.new_page(viewport={"width": 1024, "height": 473}, device_scale_factor=2,
                                      reduced_motion="reduce")
        for i, state in enumerate(STATES, 1):
            await page.goto((HERE / "full-keyboard.html").as_uri() + "?state=" + state)
            await page.wait_for_timeout(400)
            out = HERE / f"{i}-{state}.png"
            await page.screenshot(path=str(out))
            print("rendered", out.name)
        await browser.close()

asyncio.run(main())
