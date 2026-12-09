package com.sabre.profilesui.qa.components;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.sabre.profilesui.qa.components.pages.LoginPage;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;

/** Baza testów E2E: prawdziwe UI, BE i Sabre, logowanie tokenem ATK z -DatkToken. */
public abstract class PlaywrightRunner {
    public static final String UI_URL = "http://localhost:3000";

    protected Playwright playwright;
    protected Browser browser;
    protected Page page;

    @BeforeClass(alwaysRun = true)
    public void initializePlaywrightAndLogin() {
        playwright = Playwright.create();
        browser = playwright.chromium().launch(new BrowserType.LaunchOptions()
                .setHeadless(!Boolean.getBoolean("headed")));
        page = browser.newContext(new Browser.NewContextOptions().setBaseURL(UI_URL)).newPage();

        new LoginPage(page).open().loginWithAtk(System.getProperty("atkToken"));
    }

    @AfterClass(alwaysRun = true)
    public void tearDown() {
        browser.close();
        playwright.close();
    }
}
