package com.sabre.profilesui.qa.components;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.Cookie;
import com.sabre.profilesui.qa.components.mocks.ApiMocks;
import org.testng.annotations.AfterClass;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.BeforeMethod;

import java.util.List;

import static com.sabre.profilesui.qa.components.PlaywrightRunner.UI_URL;

/** Baza testów integracyjnych UI: prawdziwe jest tylko UI na :3000, Sabre i BE są mockowane. */
public abstract class MockedPlaywrightRunner {
    protected Playwright playwright;
    protected Browser browser;
    protected BrowserContext context;
    protected Page page;
    protected ApiMocks mocks;

    @BeforeClass(alwaysRun = true)
    public void launchBrowser() {
        playwright = Playwright.create();
        browser = playwright.chromium().launch(new BrowserType.LaunchOptions()
                .setHeadless(!Boolean.getBoolean("headed")));
    }

    @BeforeMethod(alwaysRun = true)
    public void createContext() {
        context = browser.newContext(new Browser.NewContextOptions().setBaseURL(UI_URL));
        context.addCookies(List.of(new Cookie("atkCookie", "fake-atk-token").setUrl(UI_URL)));
        ApiMocks.blockUnmockedRequests(context);
        page = context.newPage();
        mocks = new ApiMocks(page);
    }

    @AfterMethod(alwaysRun = true)
    public void closeContext() {
        context.close();
    }

    @AfterClass(alwaysRun = true)
    public void closeBrowser() {
        browser.close();
        playwright.close();
    }
}
