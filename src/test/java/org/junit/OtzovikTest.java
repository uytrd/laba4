package org.junit;

import org.openqa.selenium.By;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.openqa.selenium.JavascriptExecutor;

import java.time.Duration;
import java.util.List;

public class OtzovikTest {

    private WebDriver driver;
    private WebDriverWait wait;

    private static final String URL = "https://otzovik.com";
    private static final String YANDEX_METRO =
            "Yandex Metro - программа для Android";
    private static final String BOTANICAL_GARDEN =
            "Ботанический сад ВятГУ (Россия, Киров)";

    @Before
    public void setup() {
        // Если chromedriver не в PATH:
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

    /**
     * Сценарий 1.
     * Поиск «яндекс» → выбор подсказки
     * «Yandex Metro - программа для Android».
     */
    @Test
    public void scenario1SearchYandexMetro() {
        driver.get(URL);

        // 1. Ждём, пока страница станет доступной:
        //    либо появится поле поиска, либо антибот-заглушка.
        WebDriverWait longWait = new WebDriverWait(driver, Duration.ofSeconds(30));

        longWait.until(driver -> {
                // Если поле поиска уже есть — можно продолжать
                if (!driver.findElements(By.id("header-search-input")).isEmpty()) {
                        return true;
                }

                // Если появилась проверка «Вы робот» — ждём, пока она исчезнет.
                // Пользователь может пройти её вручную в открытом окне браузера.
                if (driver.getPageSource().contains("Вы робот")
                        || driver.getTitle().contains("Вы робот")) {
                        System.out.println("Обнаружена проверка «Вы робот». " +
                                "Пройдите её вручную в окне браузера...");
                        return false; // продолжаем ждать
                }

                return false;
        });

        // 2. Теперь поле поиска должно быть доступно
        WebElement searchInput = wait.until(
                ExpectedConditions.visibilityOfElementLocated(
                        By.id("header-search-input")
                )
        );
        searchInput.clear();
        searchInput.sendKeys("яндекс");

        // 3. Выбор подсказки
        WebElement suggestion = wait.until(
                ExpectedConditions.elementToBeClickable(
                        By.xpath(
                                "//*[contains(@class,'prod-popup')]" +
                                "//*[contains(@class,'popup-obj')" +
                                " and contains(normalize-space(.), '" +
                                YANDEX_METRO + "')]"
                        )
                )
        );

        suggestion.click();

        wait.until(
                ExpectedConditions.titleContains(
                        "Отзывы о Yandex Metro - программа для Android"
                )
        );

        WebElement counter = wait.until(
                ExpectedConditions.visibilityOfElementLocated(
                        By.cssSelector(".reviews.tab.active .counter")
                )
        );

        String digits = counter.getText().replaceAll("\\D+", "");
        Assert.assertFalse(
                "Счётчик отзывов не содержит числа: " + counter.getText(),
                digits.isEmpty()
        );
        Assert.assertTrue(
                "Количество отзывов должно быть больше 0",
                Long.parseLong(digits) > 0
        );

        System.out.println(
                "Yandex Metro: отзывов = " + Long.parseLong(digits)
        );
    }

    /**
     * Сценарий 2.
     * Написать отзыв → выбрать ботанический сад →
     * заполнить только заголовок → предпросмотр →
     * должны появиться ошибки обязательных полей.
     */
    @Test
    public void scenario2PreviewWithErrors() {
        openReviewForm();
        selectBotanicalGarden();

        WebElement title = wait.until(
                ExpectedConditions.visibilityOfElementLocated(
                        By.id("content_title")
                )
        );

        title.clear();
        title.sendKeys("Заголовок для тестирования отзовика.");

        wait.until(
                ExpectedConditions.elementToBeClickable(
                        By.id("previewbtn")
                )
        ).click();

        List<WebElement> errors = wait.until(
                ExpectedConditions.presenceOfAllElementsLocatedBy(
                        By.cssSelector(".diError")
                )
        );

        Assert.assertFalse(
                "Ожидались ошибки валидации, но .diError не найдены",
                errors.isEmpty()
        );

        System.out.println(
                "Сценарий 2: найдено ошибок валидации = " + errors.size()
        );
    }

    /**
     * Сценарий 3*.
     * Заполнить все обязательные поля и перейти
     * на страницу предпросмотра без ошибок.
     */
    @Test
    public void scenario3PreviewSuccess() {
        openReviewForm();
        selectBotanicalGarden();
        fillRequiredReviewFields();

        // Запоминаем заголовок, чтобы потом искать его в предпросмотре
        String expectedTitle = "Отзыв о Ботаническом саде ВятГУ";

        wait.until(
                ExpectedConditions.elementToBeClickable(
                        By.id("previewbtn")
                )
        ).click();

        // 1. Ждём, что на странице появится текст нашего заголовка.
        //    Именно это означает, что предпросмотр отрисовался.
        wait.until(ExpectedConditions.textToBePresentInElementLocated(
                By.tagName("body"), expectedTitle
        ));

        // 2. Убеждаемся, что ошибок валидации нет
        Assert.assertTrue(
                "После предпросмотра остались ошибки .diError",
                driver.findElements(By.cssSelector(".diError")).isEmpty()
        );

        // 3. Дополнительно можно проверить, что виден блок с классом,
        //    содержащим "preview" (если он есть в разметке)
        List<WebElement> previewBlocks = driver.findElements(
                By.cssSelector("[class*='preview']")
        );
        Assert.assertFalse(
                "Не найден блок предпросмотра на странице",
                previewBlocks.isEmpty()
        );

        System.out.println(
                "Сценарий 3: предпросмотр отзыва успешно отображён."
        );
    }

    /**
     * Открывает страницу «Написать отзыв».
     */
    private void openReviewForm() {
        driver.get(URL);

        wait.until(
                ExpectedConditions.elementToBeClickable(
                        By.cssSelector(".header-postreview-btn")
                )
        ).click();

        wait.until(
                ExpectedConditions.urlContains("postreview.php")
        );
    }

    /**
     * Вводит точное название ботанического сада,
     * выбирает подсказку или подтверждает кнопкой «Далее».
     */
    private void selectBotanicalGarden() {
        WebElement productInput = wait.until(
                ExpectedConditions.visibilityOfElementLocated(
                        By.id("tproduct")
                )
        );
        productInput.clear();
        productInput.sendKeys(BOTANICAL_GARDEN);

        boolean suggestionClicked = false;

        try {
            WebElement suggestion = new WebDriverWait(
                    driver, Duration.ofSeconds(5)
            ).until(
                    ExpectedConditions.elementToBeClickable(
                            By.xpath(
                                    "//*[contains(@class,'prod-popup')]" +
                                    "//*[contains(@class,'popup-obj')" +
                                    " and contains(normalize-space(.), " +
                                    "'Ботанический сад')]"
                            )
                    )
            );
            suggestion.click();
            suggestionClicked = true;
        } catch (TimeoutException ignored) {
            // Подсказка не появилась — ниже нажмём «Далее»
        }

        if (!suggestionClicked) {
            wait.until(
                    ExpectedConditions.elementToBeClickable(
                            By.id("noproduct")
                    )
            ).click();
        }

        // После выбора объекта должна загрузиться форма отзыва
        wait.until(
                ExpectedConditions.visibilityOfElementLocated(
                        By.id("content_title")
                )
        );
    }

    /**
    * Заполняет обязательные поля формы отзыва реальными селекторами.
    */
   private void fillRequiredReviewFields(){
        // 1. Заголовок
        WebElement title = wait.until(
            ExpectedConditions.visibilityOfElementLocated(By.id("content_title"))
        );
        title.clear();
        title.sendKeys("Отзыв о Ботаническом саде ВятГУ");

        // 2. Тело отзыва — не меньше 20 слов (здесь 28 слов)
        fillContentBody(
                "Посетили ботанический сад в Кирове в выходные дни. " +
                "Красивое и ухоженное место, много интересных растений, " +
                "удобные дорожки и приятная атмосфера. Очень понравилось " +
                "гулять здесь, рекомендую всем к посещению."
        );

        // 3. Плюсы
        WebElement pros = driver.findElement(By.name("content_pros"));
        pros.clear();
        pros.sendKeys("Красивая территория, много растений, тихо и спокойно.");

        // 4. Минусы
        WebElement cons = driver.findElement(By.name("content_cons"));
        cons.clear();
        cons.sendKeys("Не очень удобно добираться без машины.");

        // 5. Время использования
        WebElement timeUsing = driver.findElement(By.name("time_using"));
        timeUsing.clear();
        timeUsing.sendKeys("1 день");

        // 6. Цена
        WebElement price = driver.findElement(By.name("price"));
        price.clear();
        price.sendKeys("300");

        // 7. Оценка
        Select rating = new Select(driver.findElement(By.id("rating0")));
        rating.selectByValue("5");

        // 8. «Рекомендовали бы друзьям» — скрытые radio, кликаем через JS
        selectRecommendYes();
   }
   /**
    * Выбирает вариант «Да» в блоке «Рекомендовали бы друзьям».
    * Нативные radio скрыты (displayed=false), поэтому используем JS-клик.
    */
   private void selectRecommendYes(){
        List<WebElement> radios = driver.findElements(
            By.cssSelector("input[name='recommend']")
        );

        if (!radios.isEmpty()) {
                // Первый radio обычно соответствует варианту «Да»
                WebElement yesRadio = radios.get(0);
                ((JavascriptExecutor) driver).executeScript(
                        "arguments[0].click();", yesRadio
                );
                System.out.println("recommend yes checked = " + yesRadio.isSelected());
                return;
        }

        // Fallback: клик по label с текстом «Да»
        List<WebElement> labels = driver.findElements(
                By.xpath("//label[contains(normalize-space(.), 'Да')]")
        );
        if (!labels.isEmpty()) {
                ((JavascriptExecutor) driver).executeScript(
                        "arguments[0].click();", labels.get(0)
                );
        }
   }
   /**
    * Заполняет textarea#content_body. Поле скрыто WYSIWYG-редактором,
    * поэтому значение устанавливается через JS с генерацией событий.
    */
   private void fillContentBody(String text){
        WebElement body = driver.findElement(By.id("content_body"));

        if (body.isDisplayed() && body.isEnabled()) {
                body.clear();
                body.sendKeys(text);
                return;
        }

        ((JavascriptExecutor) driver).executeScript(
                "var el = arguments[0];" +
                "el.value = arguments[1];" +
                "el.dispatchEvent(new Event('input', {bubbles:true}));" +
                "el.dispatchEvent(new Event('change', {bubbles:true}));",
                body, text
        );
   }
}