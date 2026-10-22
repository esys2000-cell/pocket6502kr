import asyncio, sys
from pathlib import Path
from playwright.async_api import async_playwright

HERE = Path(__file__).parent

async def main(names):
    async with async_playwright() as p:
        browser = await p.chromium.launch()
        page = await browser.new_page(viewport={"width": 1024, "height": 473}, device_scale_factor=2)
        for name in names:
            await page.goto((HERE / f"{name}.html").as_uri())
            await page.wait_for_timeout(300)
            await page.screenshot(path=str(HERE / f"{name}.png"))
            print("rendered", name)
        await browser.close()

asyncio.run(main(sys.argv[1:]))
