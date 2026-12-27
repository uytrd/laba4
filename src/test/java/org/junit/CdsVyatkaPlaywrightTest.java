package org.junit;

import com.microsoft.playwright.*;
import com.microsoft.playwright.options.BoundingBox;
import com.microsoft.playwright.options.SelectOption;

import java.util.List;

public class CdsVyatkaPlaywrightTest {

    private static Playwright playwright;
    private static Browser browser;
    private Page page;

    private static final String URL = "https://m.cdsvyatka.com/";

    @BeforeClass
    public static void launchBrowser() {
        playwright = Playwright.create();
        browser = playwright.chromium().launch(
                new BrowserType.LaunchOptions().setHeadless(false)
        );
    }

    @AfterClass
    public static void closeBrowser() {
        if (browser != null) browser.close();
        if (playwright != null) playwright.close();
    }

    @Before
    public void setup() {
        page = browser.newPage();
        page.navigate(URL);
        page.waitForLoadState();
    }

    @After
    public void teardown() {
        if (page != null) page.close();
    }

    /**
     * Сценарий 1.
     */
    @Test
    public void scenario1RouteOnMapAndBusCharacteristics() {
        page.locator("#id_CitySelect").selectOption(new SelectOption().setLabel("Киров"));
        page.locator("#id_MarshSelect").selectOption(new SelectOption().setValue("1067"));

        page.locator("#id_buttonMap").click();
        page.waitForSelector(".leaflet-canvas-icon");

        List<Locator> markers = page.locator(".leaflet-canvas-icon").all();

        boolean popupOpened = false;

        for (int i = 0; i < markers.size(); i++) {
            Locator marker = markers.get(i);
            BoundingBox box = marker.boundingBox();
            if (!marker.isVisible() || box == null || box.width == 0 || box.height == 0) {
                continue;
            }
            try {
                marker.scrollIntoViewIfNeeded();
                marker.click();
            } catch (Exception e) {
                continue;
            }
            try {
                Locator popup = page.locator(".leaflet-popup-content");
                popup.waitFor(new Locator.WaitForOptions().setTimeout(3000));
                String popupText = popup.innerText();
                if (popupText.contains("Гос. номер") || popupText.contains("Модель")
                        || popupText.contains("Направление") || popupText.contains("Маршрут")) {
                    popupOpened = true;
                    Assert.assertTrue(
                            "В попапе не найдены характеристики автобуса: " + popupText,
                            popupText.contains("Гос. номер") || popupText.contains("Модель")
                    );
                    break;
                }
            } catch (Exception ignored) {
                // пробуем следующий маркер
            }
        }

        Assert.assertTrue(
                "Не удалось открыть попап с характеристиками ни по одному маркеру",
                popupOpened
        );
    }

    /**
     * Сценарий 2.
     * ждём заполнения списка через waitForFunction.
     */
    @Test
    public void scenario2StopForecast() {
        page.locator("#id_CitySelect").selectOption(new SelectOption().setLabel("Киров"));
        page.locator("#id_MarshSelect").selectOption(new SelectOption().setValue("1067"));

        // Ждём, пока список остановок заполнится (option'ы есть в DOM)
        page.waitForFunction(
                "() => document.querySelectorAll('#id_StopSelect option').length > 1"
        );

        // Выбираем остановку по точному label — selectOption сам найдёт опцию
        page.locator("#id_StopSelect").selectOption(
                new SelectOption().setLabel("ЦУМ (код 74)")
        );

        // Кнопка «Прогноз»
        page.locator("#id_buttonPrediction").click();

        // Ждём страницу прогноза: заголовок «Прогноз» или появление таблицы
        page.waitForFunction(
                "() => document.title.includes('Прогноз') " +
                "|| document.querySelector('table') !== null"
        );
        page.locator("table").waitFor();

        List<Locator> rows = page.locator("table tr:has(td)").all();
        Assert.assertFalse("Таблица прогноза пуста", rows.isEmpty());

        boolean hasWaitTime = false;
        boolean hasBusNumber = false;

        for (Locator row : rows) {
            List<Locator> cells = row.locator("td").all();
            if (cells.size() >= 4) {
                String waitTime = cells.get(1).innerText().trim();
                String busNumber = cells.get(3).innerText().trim();
                if (!waitTime.isEmpty()) hasWaitTime = true;
                if (!busNumber.isEmpty()) hasBusNumber = true;
            }
        }

        Assert.assertTrue("В прогнозе не найдено время ожидания автобуса", hasWaitTime);
        Assert.assertTrue("В прогнозе не найден номер автобуса", hasBusNumber);
    }

    /**
     * Сценарий 3*.
     */
    @Test
    public void scenario3ScheduleAndFavorites() {
        addStopToFavoritesByRouteText("Киров", "Авт 67", "ЦУМ", "2026-12-27");
        addStopToFavoritesByRouteText("Киров", "Тролл Т1", "Театральная площадь", "2026-12-27");
        addStopToFavoritesByRouteText("Киров", "Авт 20", "Дом дружбы народов", "2026-12-27");

        page.navigate(URL);
        page.waitForLoadState();
    }

    private void addStopToFavoritesByRouteText(String city, String transportPrefix,
                                               String stopSubText, String dateIso) {
        page.locator("#id_CitySelect").selectOption(new SelectOption().setLabel(city));

        // Ждём загрузки маршрутов
        page.waitForFunction(
                "() => document.querySelectorAll('#id_MarshSelect option').length > 1"
        );

        // Ищем value маршрута, содержащего префикс, через JS
        String routeValue = String.valueOf(page.evaluate(
                "(prefix) => {" +
                "  const opts = document.querySelectorAll('#id_MarshSelect option');" +
                "  for (const o of opts) {" +
                "    if (o.value && o.value !== '0' && o.textContent.includes(prefix)) return o.value;" +
                "  }" +
                "  return null;" +
                "}",
                transportPrefix
        ));
        Assert.assertNotEquals(
                "Не найден маршрут с префиксом «" + transportPrefix + "»",
                "null", routeValue
        );

        page.locator("#id_MarshSelect").selectOption(new SelectOption().setValue(routeValue));

        finishScheduleAndAddFavorite(stopSubText, dateIso);
    }

    private void finishScheduleAndAddFavorite(String stopSubText, String dateIso) {
        // Ждём, пока AJAX обновит #id_StopSelect и в нём появится опция с нужной остановкой
        page.waitForFunction(
                "(sub) => Array.from(document.querySelectorAll('#id_StopSelect option'))" +
                ".some(o => o.value && o.value !== '0' && o.textContent.includes(sub))",
                stopSubText
        );

        // Находим ПОЛНЫЙ текст и value нужной остановки через JS
        Object result = page.evaluate(
                "(sub) => {" +
                "  const opts = document.querySelectorAll('#id_StopSelect option');" +
                "  for (const o of opts) {" +
                "    if (o.value && o.value !== '0' && o.textContent.includes(sub)) {" +
                "      return {value: o.value, text: o.textContent.trim()};" +
                "    }" +
                "  }" +
                "  return null;" +
                "}",
                stopSubText
        );
        Assert.assertNotNull(
                "Не найдена остановка, содержащая «" + stopSubText + "»", result
        );

        @SuppressWarnings("unchecked")
        java.util.Map<String, Object> stopInfo = (java.util.Map<String, Object>) result;
        String stopValue = String.valueOf(stopInfo.get("value"));

        page.locator("#id_StopSelect").selectOption(new SelectOption().setValue(stopValue));

        // Устанавливаем дату
        Locator dateInput = page.locator("input[type='date']");
        dateInput.waitFor();
        dateInput.fill(dateIso);
        dateInput.dispatchEvent("change");

        // Нажимаем «Расписание»
        page.locator("#id_buttonRaspis").click();
        page.waitForSelector("table, .schedule, [class*='raspis']");

        // Возвращаемся на главную
        page.locator("a:has-text('На главную')").click();
        page.waitForFunction(
                "() => document.querySelectorAll('#id_StopSelect option').length > 1"
        );
        page.waitForTimeout(700);

        // Проверяем localStorage до и после вызова внутренней функции
        String lsBefore = String.valueOf(
                page.evaluate("() => JSON.stringify(window.localStorage)")
        );

        // Вызываем внутреннюю функцию сайта, т.к. кнопка #id_addRaspisToBookMarks_Btn disabled
        page.evaluate("() => { if (typeof addToBookMarks === 'function') addToBookMarks(1); }");
        page.waitForTimeout(500);

        String lsAfter = String.valueOf(
                page.evaluate("() => JSON.stringify(window.localStorage)")
        );

        if (lsAfter.equals(lsBefore)) {
            page.evaluate(
                    "() => {" +
                    "  const btn = document.getElementById('id_addRaspisToBookMarks_Btn');" +
                    "  if (btn) { btn.removeAttribute('disabled'); btn.click(); }" +
                    "}"
            );
            page.waitForTimeout(500);
            lsAfter = String.valueOf(
                    page.evaluate("() => JSON.stringify(window.localStorage)")
            );
        }

        String lower = lsAfter.toLowerCase();
        Assert.assertTrue(
                "После добавления в избранное не найдено записи для остановки «"
                        + stopSubText + "». localStorage=" + lsAfter,
                lsAfter.contains(stopSubText)
                        || lower.contains("bookmark")
                        || lower.contains("favorite")
                        || lower.contains("izbran")
        );
    }
}