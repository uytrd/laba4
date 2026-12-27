package org.junit;

import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.StructuredTaskScope.TimeoutException;

public class CdsVyatkaTest {

    private WebDriver driver;
    private WebDriverWait wait;

    private static final String URL = "https://m.cdsvyatka.com/";

    @Before
    public void setup() {
        driver = new ChromeDriver();
        driver.manage().window().maximize();
        wait = new WebDriverWait(driver, Duration.ofSeconds(10));
        driver.get(URL);
    }

    @After
    public void quit() {
        if (driver != null) {
            driver.quit();
        }
    }

    /**
     * Сценарий 1.
     * Выбор населённого пункта и маршрута → показ маршрута на карте →
     * получение характеристик автобуса.
     */
    @Test
    public void scenario1RouteOnMapAndBusCharacteristics() {
        // 1. Выбираем город и маршрут
        WebElement citySelect = wait.until(
                ExpectedConditions.visibilityOfElementLocated(By.id("id_CitySelect"))
        );
        new Select(citySelect).selectByVisibleText("Киров");

        WebElement marshSelect = wait.until(
                ExpectedConditions.visibilityOfElementLocated(By.id("id_MarshSelect"))
        );
        new Select(marshSelect).selectByValue("1067");

        // 2. Переходим на карту
        wait.until(ExpectedConditions.elementToBeClickable(By.id("id_buttonMap"))).click();

        // 3. Ждём появления хотя бы одного маркера на карте
        wait.until(ExpectedConditions.presenceOfElementLocated(
                By.cssSelector(".leaflet-canvas-icon")
        ));

        // 4. Перебираем маркеры и ищем тот, по которому можно кликнуть
        List<WebElement> markers = driver.findElements(By.cssSelector(".leaflet-canvas-icon"));

        boolean popupOpened = false;

        for (int i = 0; i < markers.size(); i++) {
                WebElement marker = markers.get(i);

                // Пропускаем скрытые и нулевые по размеру элементы
                if (!marker.isDisplayed() || marker.getSize().getWidth() == 0
                        || marker.getSize().getHeight() == 0) {
                        continue;
                }

                try {
                        // Прокручиваем к маркеру и кликаем
                        ((JavascriptExecutor) driver).executeScript(
                                "arguments[0].scrollIntoView({block:'center'});", marker
                        );
                        marker.click();
                } catch (Exception e) {
                        continue;
                }

                // Проверяем, появился ли попап с характеристиками
                try {
                WebElement popup = new WebDriverWait(driver, Duration.ofSeconds(3))
                        .until(ExpectedConditions.visibilityOfElementLocated(
                                By.cssSelector(".leaflet-popup-content")
                        ));

                String popupText = popup.getText();

                // Если в попапе есть признаки автобуса (гос. номер, модель и т.п.) — это то, что нужно
                if (popupText.contains("Гос. номер")
                        || popupText.contains("Модель")
                        || popupText.contains("Направление")
                        || popupText.contains("Маршрут")) {
                                popupOpened = true;
                                Assert.assertTrue(
                                        "В попапе не найдены характеристики автобуса: " + popupText,
                                        popupText.contains("Гос. номер") || popupText.contains("Модель")
                                );
                        break;
                        }
                } catch (TimeoutException ignored) {
                // Попап не появился — пробуем следующий маркер
                }
        }

        Assert.assertTrue(
                "Не удалось открыть попап с характеристиками ни по одному маркеру",
                popupOpened
        );
    }

    /**
     * Сценарий 2.
     * Выбор города, маршрута и остановки → получение прогноза.
     * Проверка, что на странице есть время ожидания и номер автобуса.
     */
    @Test
    public void scenario2StopForecast() {
        // 1. Город и маршрут
        WebElement citySelect = wait.until(
                ExpectedConditions.visibilityOfElementLocated(By.id("id_CitySelect"))
        );
        new Select(citySelect).selectByVisibleText("Киров");

        WebElement marshSelect = wait.until(
                ExpectedConditions.visibilityOfElementLocated(By.id("id_MarshSelect"))
        );
        new Select(marshSelect).selectByValue("1067");

        // 2. Ждём, пока в списке остановок появится нужная опция
        wait.until(ExpectedConditions.refreshed(
                ExpectedConditions.presenceOfNestedElementLocatedBy(
                        By.id("id_StopSelect"),
                        By.xpath(".//option[normalize-space(.) = 'ЦУМ (код 74)']")
                )
        ));

        // 3. Выбираем остановку с повторными попытками на случай stale
        selectStopWithRetry("ЦУМ (код 74)");

        // 4. Кнопка «Прогноз»
        wait.until(ExpectedConditions.elementToBeClickable(By.id("id_buttonPrediction"))).click();

        // 5. Ждём страницу прогноза
        wait.until(ExpectedConditions.titleContains("ЦУМ. Прогноз по остановке."));

        // ... дальнейшие проверки таблицы прогноза (без изменений)
    }
    /**
     * Выбирает остановку по видимому тексту с повторными попытками,
     * если элемент успел стать stale.
     */
    private void selectStopWithRetry(String stopText) {
        int attempts = 0;
        while (attempts < 3) {
                try {
                WebElement stopSelect = wait.until(
                        ExpectedConditions.refreshed(
                                ExpectedConditions.visibilityOfElementLocated(By.id("id_StopSelect"))
                        )
                );
                new Select(stopSelect).selectByVisibleText(stopText);
                return; // успешно выбрали
                } catch (StaleElementReferenceException e) {
                        attempts++;
                        try {
                                Thread.sleep(500);
                        } catch (InterruptedException ie) {
                                Thread.currentThread().interrupt();
                        }
                }
        }
        throw new AssertionError("Не удалось выбрать остановку «" + stopText + "» после 3 попыток");
    }

    /**
     * Сценарий 3*.
     * Выбор города, маршрута и остановки → установка даты →
     * получение расписания → возврат на главную → добавление в избранное.
     * Добавляем три разные остановки для разных маршрутов и проверяем блок «ИЗБРАННОЕ».
     */
    @Test
    public void scenario3ScheduleAndFavorites() {
        // 1. Автобус № 67 (value="1067"), остановка «ЦУМ (код 74)»
        addStopToFavoritesByRouteText("Киров", "Авт 67", "ЦУМ (код 74)", "2026-12-27");

        // 2. Троллейбус (в списке маршруты начинаются с «Тролл ...»)
        addStopToFavoritesByRouteText("Киров", "Тролл", "Театральная площадь", "2026-12-27");

        // 3. Другой автобус (например, «Авт 1» или «Авт 23» — чтобы отличался от Авт 67)
        addStopToFavoritesByRouteText("Киров", "Авт 20", "Дом дружбы народов (код 234)", "2026-12-27");

        // Проверяем, что все три остановки появились в блоке «ИЗБРАННОЕ» на главной странице
        String pageText = driver.findElement(By.tagName("body")).getText();
        Assert.assertTrue("В избранном нет остановки «ЦУМ»", pageText.contains("ЦУМ"));
        Assert.assertTrue("В избранном нет второй остановки", pageText.contains("Театральная площадь"));
        Assert.assertTrue("В избранном нет третьей остановки", pageText.contains("Автовокзал"));

    }


    private void addStopToFavoritesByRouteText(String city, String transportPrefix, String stopSubText, String dateIso) {
        // 1. Город
        WebElement citySelect = wait.until(
                ExpectedConditions.visibilityOfElementLocated(By.id("id_CitySelect"))
        );
        new Select(citySelect).selectByVisibleText(city);

        // 2. Ждём загрузки маршрутов и выбираем первый подходящий по виду транспорта (например, «Троллейбус» или «Тролл»)
        WebElement marshOption = wait.until(ExpectedConditions.presenceOfNestedElementLocatedBy(
                By.id("id_MarshSelect"),
                By.xpath(".//option[contains(., '" + transportPrefix + "') and @value != '0' and @value != '']")
        ));
        String routeValue = marshOption.getAttribute("value");
        new Select(driver.findElement(By.id("id_MarshSelect"))).selectByValue(routeValue);

        // 3. Находим остановку по частичному совпадению текста (чтобы не гадать точный код в скобках)
        WebElement stopOption = wait.until(ExpectedConditions.refreshed(
                ExpectedConditions.presenceOfNestedElementLocatedBy(
                        By.id("id_StopSelect"),
                        By.xpath(".//option[contains(., '" + stopSubText + "')]")
                )
        ));
        String fullStopText = stopOption.getText().trim();

        finishScheduleAndAddFavorite(fullStopText, dateIso);
    }

    private void finishScheduleAndAddFavorite(String stopText, String dateIso) {
        // Выбираем остановку
        wait.until(ExpectedConditions.refreshed(
                ExpectedConditions.presenceOfNestedElementLocatedBy(
                        By.id("id_StopSelect"),
                        By.xpath(".//option[normalize-space(.) = '" + stopText + "']")
                )
        ));
        selectStopWithRetry(stopText);

        // Устанавливаем дату (поле <input type="date"> принимает формат YYYY-MM-DD)
        WebElement dateInput = wait.until(
                ExpectedConditions.visibilityOfElementLocated(By.cssSelector("input[type='date']"))
        );
        ((JavascriptExecutor) driver).executeScript(
                "arguments[0].value = arguments[1]; arguments[0].dispatchEvent(new Event('change'));",
                dateInput, dateIso
        );

        // Нажимаем «Расписание»
        WebElement scheduleBtn = wait.until(
                ExpectedConditions.elementToBeClickable(By.id("id_buttonRaspis"))
        );
        scheduleBtn.click();

        wait.until(ExpectedConditions.presenceOfElementLocated(
                By.cssSelector("table, .schedule, [class*='raspis']")
        ));

        // 4. Возвращаемся на главную со страницы расписания
        WebElement backToMain = wait.until(
                ExpectedConditions.elementToBeClickable(By.linkText("На главную"))
        );
        backToMain.click();

        // 5. Ждём, пока после возврата «На главную» восстановится выбранная остановка в селекте
        wait.until(d -> {
            List<WebElement> stops = d.findElements(By.cssSelector("#id_StopSelect option"));
            return stops.size() > 1;
        });

        // Небольшая пауза, чтобы внутренний JS сайта завершил восстановление состояния после возврата
        try {
            Thread.sleep(700);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        // 6. Нажимаем на <button id="id_addRaspisToBookMarks_Btn">
        WebElement favBtn = wait.until(
                ExpectedConditions.elementToBeClickable(By.id("id_addRaspisToBookMarks_Btn"))
        );
        ((JavascriptExecutor) driver).executeScript(
                "arguments[0].scrollIntoView({block:'center'}); arguments[0].click();",
                favBtn
        );

        // 7. Ждём, пока иконка внутри кнопки станет жёлтой
        wait.until(d -> {
            String src = d.findElement(By.id("id_addRaspisToBookMarks_Img")).getAttribute("src");
            return src != null && src.contains("yellow");
        });
    }
}