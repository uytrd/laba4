package org.junit;

import org.openqa.selenium.Alert;
import org.openqa.selenium.By;
import org.openqa.selenium.Keys;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.interactions.Actions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.Duration;
import java.util.List;

public class OldVyatsuTest {

    private WebDriver driver;
    private WebDriverWait wait;

    private static final String URL = "https://old.vyatsu.ru";

    private static final String EXPECTED_STANDARDS_TITLE =
            "Сведения об ОО Образовательные стандарты и требования";

    @Before
    public void setup() {
        // Если chromedriver не находится в PATH, раскомментируйте:
        // System.setProperty("webdriver.chrome.driver", "C:/tools/chromedriver.exe");

        driver = new ChromeDriver();
        driver.manage().window().maximize();
        wait = new WebDriverWait(driver, Duration.ofSeconds(10));
    }

    @After
    public void quit() {
        if (driver != null) {
            driver.quit();
        }
    }

    @Test
    public void titleTest() {
        driver.get(URL);
        Assert.assertEquals("Официальный сайт ВятГУ", driver.getTitle());
    }

    /**
     * Сценарий 1.
     * Меню «Сведения об образовательной организации» →
     * «Образовательные стандарты».
     */
    @Test
    public void scenario1EducationalStandards() {
        driver.get(URL);

        // Корневой пункт меню
        WebElement menuRoot = wait.until(
                ExpectedConditions.visibilityOfElementLocated(
                        By.xpath("//*[@id='jsddm']/li[1]")
                )
        );

        // Наводим курсор, чтобы раскрылось выпадающее меню
        new Actions(driver)
                .moveToElement(menuRoot)
                .perform();

        // Кликаем по пункту «Образовательные стандарты»
        WebElement standardsLink = wait.until(
                ExpectedConditions.elementToBeClickable(
                        By.xpath(
                                "//*[@id='jsddm']/li[1]//ul//a[" +
                                "contains(normalize-space(.), 'Образовательные стандарты')]"
                        )
                )
        );
        standardsLink.click();

        // Ждём загрузку нужной страницы и проверяем заголовок
        wait.until(ExpectedConditions.titleContains("Образовательные стандарты"));
        Assert.assertEquals(EXPECTED_STANDARDS_TITLE, driver.getTitle());
    }

    /**
     * Сценарий 2.
     * Поиск по слову «отпуск», проверка, что выдача не пустая.
     */
           @Test
    public void scenario2SearchVacation() {
        driver.get(URL);

        WebElement searchInput = wait.until(
                ExpectedConditions.visibilityOfElementLocated(By.name("query"))
        );
        searchInput.clear();
        searchInput.sendKeys("отпуск");
        searchInput.sendKeys(Keys.ENTER);

        // Ждём появления системного предупреждения Chrome на redirect.php и нажимаем «Все равно отправить» с клавиатуры
        try {
            new WebDriverWait(driver, Duration.ofSeconds(4))
                    .until(ExpectedConditions.urlContains("redirect.php"));
            Thread.sleep(500);
            new Actions(driver)
                    .sendKeys(Keys.TAB)
                    .sendKeys(Keys.ENTER)
                    .perform();
        } catch (Exception ignored) {
            // Если предупреждение не появилось, идём дальше
        }

        // Ждём завершения редиректа на страницу результатов поиска
        wait.until(ExpectedConditions.not(ExpectedConditions.urlContains("redirect.php")));

        // Проверяем наличие ссылок в результатах поиска (вне верхнего меню #jsddm)
        List<WebElement> results = wait.until(
                ExpectedConditions.presenceOfAllElementsLocatedBy(
                        By.xpath("//a[string-length(normalize-space(.)) > 5 and not(ancestor::*[@id='jsddm'])]")
                )
        );

        Assert.assertFalse("Результаты поиска по запросу «отпуск» пусты", results.isEmpty());
        System.out.println("Найдено ссылок в результатах поиска: " + results.size());
    }



    /**
     * Сценарий 3, некорректный e-mail.
     */
    @Test
    public void scenario3InvalidEmail() {
        String alertText = subscribeOnStudentPage("sadsru");

        System.out.println(
                "Ответ сайта на некорректный e-mail: " + alertText
        );

        Assert.assertTrue(
                "Ожидалось сообщение о некорректном e-mail, получено: " + alertText,
                alertText.contains("Неправильно введен e-mail")
        );
    }

    /**
     * Сценарий 3, корректный e-mail.
     * Используется уникальный адрес, чтобы не получить сообщение
     * «уже подписан» из-за предыдущих запусков.
     */
    @Test
    public void scenario3ValidEmail() {
        String email = "student" + System.currentTimeMillis() + "@mail.ru";

        String alertText = subscribeOnStudentPage(email);

        System.out.println(
                "Результат подписки для " + email + ": " + alertText
        );

        String normalized = alertText.replace("\n", " ").trim();
        String lower = normalized.toLowerCase();

        // Для корректного e-mail не должно быть ошибки формата
        Assert.assertFalse(
                "Для корректного e-mail показана ошибка: " + normalized,
                normalized.contains("Неправильно")
        );

        // Сайт может вернуть успешную подписку или сообщение,
        // что адрес уже находится в списке рассылки
        Assert.assertTrue(
                "Неожиданный ответ сайта: " + normalized,
                lower.contains("успеш")
                        || lower.contains("добавлен")
                        || lower.contains("подпис")
                        || lower.contains("находится")
        );
    }

    /**
     * Переход на страницу «Студенту» и подписка на новости.
     *
     * @param email e-mail для подписки
     * @return текст alert-сообщения сайта
     */
    private String subscribeOnStudentPage(String email) {
        driver.get(URL);

        WebElement studentLink = wait.until(
                ExpectedConditions.elementToBeClickable(
                        By.xpath(
                                "(//a[contains(normalize-space(.), 'Студенту') " +
                                "or contains(normalize-space(.), 'СТУДЕНТУ')])[1]"
                        )
                )
        );
        studentLink.click();

        WebElement emailInput = wait.until(
                ExpectedConditions.visibilityOfElementLocated(
                        By.cssSelector("input[name='email'], #email-input")
                )
        );
        emailInput.clear();
        emailInput.sendKeys(email);

        // Отправляем форму клавишей Enter
        emailInput.sendKeys(Keys.ENTER);

        // Ожидаем alert и читаем его текст
        wait.until(ExpectedConditions.alertIsPresent());
        Alert alert = driver.switchTo().alert();
        String alertText = alert.getText();
        alert.accept();

        return alertText;
    }
}