package com.sabre.profilesui.qa.components;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.sabre.profilesui.qa.components.pages.LoginPage;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;

public abstract class PlaywrightRunner {
    public static final String UI_URL = "http://localhost:3000";
    protected static String atkToken = System.getProperty("atkToken");

    protected Playwright playwright;
    protected Browser browser;
    protected Page page;

    @BeforeClass(alwaysRun = true)
    public void initializePlaywrightAndLogin() {
        playwright = Playwright.create();
        browser = playwright.chromium().launch(new BrowserType.LaunchOptions()
                .setHeadless(!Boolean.getBoolean("headed")));
        page = browser.newContext(new Browser.NewContextOptions().setBaseURL(UI_URL)).newPage();

        if (shouldLoginAtStart()) {
            loginWithAtk(atkToken);
        }
    }

    protected boolean shouldLoginAtStart() {
        return true;
    }

    protected void loginWithAtk(String token) {
        new LoginPage(page).open().loginWithAtk(token);
    }

    @AfterClass(alwaysRun = true)
    public void tearDown() {
        browser.close();
        playwright.close();
    }
}
