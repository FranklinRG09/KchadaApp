package com.proy.kchada.activities;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.proy.kchada.R;
import com.proy.kchada.marketplace.FriendlyError;
import com.proy.kchada.marketplace.MarketplaceClient;
import com.proy.kchada.marketplace.PostItem;
import com.proy.kchada.marketplace.PostPhotoCarousel;

import java.math.BigDecimal;
import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class PostEditorActivity extends AppCompatActivity {

    public static final String EXTRA_POST_ID = "edit_post_id";

    private EditText title;
    private EditText description;
    private EditText price;
    private EditText url1;
    private EditText url2;
    private EditText url3;

    private Spinner category;
    private Spinner condition;
    private Spinner department;

    private TextView error;
    private Button save;
    private ProgressBar progress;
    private ImageView image;
    private TextView count;
    private TextView dots;

    private String postId = "";
    private String ownerId = "";
    private String currentUserId = "";
    private String savedCategory = "";
    private String savedDepartment = "";

    private Call<JsonArray> categoriesCall;
    private Call<JsonArray> departmentsCall;


    private final List<String> categories = new ArrayList<>(
            Arrays.asList(
                    "Tecnología",
                    "Vehículos",
                    "Moda",
                    "Hogar",
                    "Electrodomésticos",
                    "Deportes",
                    "Videojuegos",
                    "Belleza",
                    "Herramientas",
                    "Mascotas",
                    "Libros",
                    "Otros"
            )
    );


    private final List<String> departments = new ArrayList<>(
            Arrays.asList(
                    "Ahuachapán",
                    "Santa Ana",
                    "Sonsonate",
                    "Chalatenango",
                    "La Libertad",
                    "San Salvador",
                    "Cuscatlán",
                    "La Paz",
                    "Cabañas",
                    "San Vicente",
                    "Usulután",
                    "San Miguel",
                    "Morazán",
                    "La Unión"
            )
    );

    private ArrayAdapter<String> categoryAdapter;
    private ArrayAdapter<String> departmentAdapter;

    public static void open(Context context, String postId) {

        Intent intent = new Intent(
                context,
                PostEditorActivity.class
        );

        intent.putExtra(EXTRA_POST_ID, postId);
        context.startActivity(intent);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        WindowCompat.setDecorFitsSystemWindows(
                getWindow(),
                false
        );

        setContentView(R.layout.activity_post_editor);

        View root = findViewById(R.id.editorRoot);

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, insets) -> {

                    Insets top = insets.getInsets(
                            WindowInsetsCompat.Type.statusBars()
                    );

                    Insets bottom = insets.getInsets(
                            WindowInsetsCompat.Type.navigationBars()
                                    | WindowInsetsCompat.Type.ime()
                    );

                    view.setPadding(
                            0,
                            top.top,
                            0,
                            bottom.bottom
                    );

                    return insets;
                }
        );

        ViewCompat.requestApplyInsets(root);

        postId = getIntent().getStringExtra(EXTRA_POST_ID);

        if (postId == null || postId.isBlank()) {
            finish();
            return;
        }

        title = findViewById(R.id.editorTitle);
        description = findViewById(R.id.editorDescription);
        price = findViewById(R.id.editorPrice);

        category = findViewById(R.id.editorCategory);
        condition = findViewById(R.id.editorCondition);
        department = findViewById(R.id.editorDepartment);

        url1 = findViewById(R.id.editorUrl1);
        url2 = findViewById(R.id.editorUrl2);
        url3 = findViewById(R.id.editorUrl3);

        error = findViewById(R.id.editorError);
        save = findViewById(R.id.editorSave);
        progress = findViewById(R.id.editorProgress);
        image = findViewById(R.id.editorImage);
        count = findViewById(R.id.editorImageCount);
        dots = findViewById(R.id.editorImageDots);

        ArrayAdapter<String> conditionAdapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_spinner_item,
                        new String[]{"Nuevo", "Usado"}
                );

        conditionAdapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        condition.setAdapter(conditionAdapter);

        categoryAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                categories
        );

        categoryAdapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        category.setAdapter(categoryAdapter);

        departmentAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                departments
        );

        departmentAdapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        department.setAdapter(departmentAdapter);

        findViewById(R.id.editorBack)
                .setOnClickListener(v -> finish());

        findViewById(R.id.editorPreview)
                .setOnClickListener(v -> preview());

        save.setEnabled(false);
        save.setOnClickListener(v -> submit());

        loadCategories();
        loadDepartments();
        loadUser();
    }

    private int findIndex(
            List<String> values,
            String selected
    ) {

        if (selected == null || selected.isBlank()) {
            return -1;
        }

        for (int i = 0; i < values.size(); i++) {

            if (values.get(i).equalsIgnoreCase(
                    selected.trim()
            )) {
                return i;
            }
        }

        return -1;
    }

    private void selectCategory(String value) {

        savedCategory = value == null
                ? ""
                : value.trim();

        int index = findIndex(
                categories,
                savedCategory
        );

        if (index >= 0) {
            category.setSelection(index);
        } else if (!savedCategory.isBlank()) {
            showError(
                    "La categoría guardada ya no está disponible. "
                            + "Selecciona una categoría válida."
            );
        }
    }

    private void selectDepartment(String value) {

        savedDepartment = value == null
                ? ""
                : value.trim();

        int index = findIndex(
                departments,
                savedDepartment
        );

        if (index >= 0) {
            department.setSelection(index);
        } else if (!savedDepartment.isBlank()) {
            showError(
                    "El departamento guardado no está disponible. "
                            + "Selecciona uno válido."
            );
        }
    }

    private List<String> parseCatalog(JsonArray array) {

        List<String> values = new ArrayList<>();

        for (JsonElement element : array) {

            String value = "";

            if (element.isJsonPrimitive()) {

                value = element.getAsString().trim();

            } else if (element.isJsonObject()) {

                JsonObject object = element.getAsJsonObject();

                for (String key : new String[]{
                        "name", "label", "value"
                }) {

                    if (object.has(key)
                            && !object.get(key).isJsonNull()
                            && object.get(key).isJsonPrimitive()) {

                        value = object.get(key)
                                .getAsString()
                                .trim();

                        break;
                    }
                }
            }

            if (!value.isBlank()
                    && findIndex(values, value) < 0) {

                values.add(value);
            }
        }

        return values;
    }

    private void loadCategories() {

        categoriesCall = MarketplaceClient.api(this)
                .categories();

        categoriesCall.enqueue(new Callback<JsonArray>() {

            @Override
            public void onResponse(
                    @NonNull Call<JsonArray> call,
                    @NonNull Response<JsonArray> response
            ) {

                if (isFinishing()
                        || isDestroyed()
                        || !response.isSuccessful()
                        || response.body() == null) {
                    return;
                }

                List<String> values = parseCatalog(
                        response.body()
                );

                if (values.isEmpty()) {
                    return;
                }

                String selected = savedCategory;

                if (selected.isBlank()
                        && category.getSelectedItem() != null) {

                    selected = category.getSelectedItem().toString();
                }

                categories.clear();
                categories.addAll(values);

                categoryAdapter.notifyDataSetChanged();

                selectCategory(selected);
            }

            @Override
            public void onFailure(
                    @NonNull Call<JsonArray> call,
                    @NonNull Throwable throwable
            ) {
            }
        });
    }

    private void loadDepartments() {

        departmentsCall = MarketplaceClient.api(this)
                .departments();

        departmentsCall.enqueue(new Callback<JsonArray>() {

            @Override
            public void onResponse(
                    @NonNull Call<JsonArray> call,
                    @NonNull Response<JsonArray> response
            ) {

                if (isFinishing()
                        || isDestroyed()
                        || !response.isSuccessful()
                        || response.body() == null) {
                    return;
                }

                List<String> values = parseCatalog(
                        response.body()
                );

                if (values.isEmpty()) {
                    return;
                }

                String selected = savedDepartment;

                if (selected.isBlank()
                        && department.getSelectedItem() != null) {

                    selected = department.getSelectedItem().toString();
                }

                departments.clear();
                departments.addAll(values);

                departmentAdapter.notifyDataSetChanged();

                selectDepartment(selected);
            }

            @Override
            public void onFailure(
                    @NonNull Call<JsonArray> call,
                    @NonNull Throwable throwable
            ) {
            }
        });
    }

    private void loadUser() {

        MarketplaceClient.api(this)
                .myProfile()
                .enqueue(new Callback<JsonObject>() {

                    @Override
                    public void onResponse(
                            @NonNull Call<JsonObject> call,
                            @NonNull Response<JsonObject> response
                    ) {

                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        if (!response.isSuccessful()
                                || response.body() == null) {

                            showError(
                                    "No se pudo comprobar la cuenta."
                            );
                            return;
                        }

                        currentUserId = PostItem.first(
                                PostItem.text(
                                        response.body(),
                                        "userId"
                                ),
                                PostItem.text(
                                        response.body(),
                                        "id"
                                )
                        );

                        loadPost();
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<JsonObject> call,
                            @NonNull Throwable throwable
                    ) {

                        if (!isFinishing() && !isDestroyed()) {

                            showError(
                                    FriendlyError.fromThrowable(throwable)
                            );
                        }
                    }
                });
    }

    private void loadPost() {

        MarketplaceClient.api(this)
                .post(postId)
                .enqueue(new Callback<JsonObject>() {

                    @Override
                    public void onResponse(
                            @NonNull Call<JsonObject> call,
                            @NonNull Response<JsonObject> response
                    ) {

                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        if (!response.isSuccessful()
                                || response.body() == null) {

                            showError(
                                    FriendlyError.fromResponse(response)
                            );
                            return;
                        }

                        PostItem post = new PostItem(
                                response.body()
                        );

                        ownerId = post.ownerId;

                        if (currentUserId.isBlank()
                                || !currentUserId.equals(ownerId)) {

                            showError(
                                    "Solo el vendedor puede editar esta publicación."
                            );
                            return;
                        }

                        title.setText(post.title);
                        description.setText(post.description);

                        price.setText(
                                String.format(
                                        Locale.US,
                                        "%.2f",
                                        post.price
                                )
                        );

                        selectCategory(post.category);
                        selectDepartment(post.department);

                        condition.setSelection(
                                "USED".equalsIgnoreCase(post.condition)
                                        ? 1
                                        : 0
                        );

                        url1.setText(
                                post.imageUrls.size() > 0
                                        ? post.imageUrls.get(0)
                                        : ""
                        );

                        url2.setText(
                                post.imageUrls.size() > 1
                                        ? post.imageUrls.get(1)
                                        : ""
                        );

                        url3.setText(
                                post.imageUrls.size() > 2
                                        ? post.imageUrls.get(2)
                                        : ""
                        );

                        preview();
                        save.setEnabled(true);
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<JsonObject> call,
                            @NonNull Throwable throwable
                    ) {

                        if (!isFinishing() && !isDestroyed()) {

                            showError(
                                    FriendlyError.fromThrowable(throwable)
                            );
                        }
                    }
                });
    }

    private boolean https(String value) {

        if (value == null
                || value.isBlank()
                || value.length() > 700) {
            return false;
        }

        try {

            URI uri = URI.create(value);

            return "https".equalsIgnoreCase(uri.getScheme())
                    && uri.getHost() != null
                    && !uri.getHost().isBlank()
                    && uri.getUserInfo() == null
                    && uri.getRawFragment() == null;

        } catch (Exception ignored) {

            return false;
        }
    }

    private List<String> images() {

        List<String> urls = new ArrayList<>();

        for (EditText input : new EditText[]{
                url1, url2, url3
        }) {

            String url = input.getText()
                    .toString()
                    .trim();

            if (url.isEmpty()) {
                continue;
            }

            if (!https(url) || urls.contains(url)) {

                input.setError(
                        "Introduce una URL HTTPS válida y sin duplicados"
                );

                return null;
            }

            urls.add(url);
        }

        return urls;
    }

    private void preview() {

        List<String> urls = images();

        if (urls == null) {
            return;
        }

        PostPhotoCarousel.bind(
                image,
                count,
                dots,
                urls,
                null
        );
    }

    private void submit() {

        if (currentUserId.isBlank()
                || !currentUserId.equals(ownerId)) {

            showError(
                    "Solo el vendedor puede editar esta publicación."
            );
            return;
        }

        String name = title.getText()
                .toString()
                .trim();

        String body = description.getText()
                .toString()
                .trim();

        if (category.getSelectedItem() == null
                || department.getSelectedItem() == null) {

            showError(
                    "Selecciona la categoría y el departamento."
            );
            return;
        }

        String categoryValue = category
                .getSelectedItem()
                .toString()
                .trim();

        String departmentValue = department
                .getSelectedItem()
                .toString()
                .trim();

        if (name.isEmpty()
                || body.isEmpty()
                || categoryValue.isEmpty()
                || departmentValue.isEmpty()) {

            showError(
                    "Completa todos los campos del producto."
            );
            return;
        }

        if (name.length() > 100
                || body.length() > 1000
                || categoryValue.length() > 60
                || departmentValue.length() > 80) {

            showError(
                    "Uno de los campos supera la longitud permitida."
            );
            return;
        }

        if (findIndex(categories, categoryValue) < 0) {

            showError(
                    "Selecciona una categoría válida."
            );
            return;
        }

        if (findIndex(departments, departmentValue) < 0) {

            showError(
                    "Selecciona un departamento válido."
            );
            return;
        }

        BigDecimal amount;

        try {

            amount = new BigDecimal(
                    price.getText()
                            .toString()
                            .trim()
            );

            if (amount.signum() < 0
                    || amount.compareTo(
                    new BigDecimal("9999999.00")
            ) > 0
                    || amount.scale() > 2) {

                throw new NumberFormatException();
            }

        } catch (Exception exception) {

            price.setError(
                    "Introduce un precio válido con hasta dos decimales"
            );
            return;
        }

        List<String> urls = images();

        if (urls == null) {
            return;
        }

        JsonObject changes = new JsonObject();

        changes.addProperty("title", name);
        changes.addProperty("description", body);
        changes.addProperty("price", amount);
        changes.addProperty("category", categoryValue);

        changes.addProperty(
                "condition",
                condition.getSelectedItemPosition() == 1
                        ? "USED"
                        : "NEW"
        );

        changes.addProperty(
                "department",
                departmentValue
        );

        changes.addProperty(
                "imageUrl",
                urls.isEmpty() ? "" : urls.get(0)
        );

        JsonArray photos = new JsonArray();

        for (String url : urls) {
            photos.add(url);
        }

        changes.add("imageUrls", photos);

        save.setEnabled(false);
        progress.setVisibility(View.VISIBLE);
        error.setVisibility(View.GONE);

        MarketplaceClient.api(this)
                .editPublication(postId, changes)
                .enqueue(new Callback<JsonObject>() {

                    @Override
                    public void onResponse(
                            @NonNull Call<JsonObject> call,
                            @NonNull Response<JsonObject> response
                    ) {

                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        save.setEnabled(true);
                        progress.setVisibility(View.GONE);

                        if (response.isSuccessful()) {

                            setResult(RESULT_OK);
                            finish();

                        } else {

                            showError(
                                    FriendlyError.fromResponse(response)
                            );
                        }
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<JsonObject> call,
                            @NonNull Throwable throwable
                    ) {

                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        save.setEnabled(true);
                        progress.setVisibility(View.GONE);

                        showError(
                                FriendlyError.fromThrowable(throwable)
                        );
                    }
                });
    }

    private void showError(String message) {

        error.setText(message);
        error.setVisibility(View.VISIBLE);
    }

    @Override
    protected void onDestroy() {

        if (categoriesCall != null) {
            categoriesCall.cancel();
        }

        if (departmentsCall != null) {
            departmentsCall.cancel();
        }

        super.onDestroy();
    }
}