package com.proy.kchada.fragments;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.proy.kchada.R;
import com.proy.kchada.marketplace.FriendlyError;
import com.proy.kchada.marketplace.MarketplaceClient;
import com.proy.kchada.marketplace.PostPhotoCarousel;
import com.proy.kchada.offline.PendingPostStore;
import com.proy.kchada.activities.MainActivity;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class NewPostFragment extends Fragment {

    private EditText title;
    private EditText description;
    private EditText price;
    private EditText url1;
    private EditText url2;
    private EditText url3;

    private Spinner category;
    private Spinner condition;
    private Spinner department;

    private ImageView image;

    private TextView hint;
    private TextView indicator;
    private TextView titleCount;
    private TextView descriptionCount;
    private TextView error;
    private TextView locationText;

    private ProgressBar progress;
    private Button publish;

    private Call<JsonArray> categoriesCall;
    private Call<JsonArray> departmentsCall;
    private Call<JsonObject> publishCall;

    private SharedPreferences prefs;
    private boolean sending;

    private final List<String> categoryValues =
            new ArrayList<>();

    private final List<String> departmentValues =
            new ArrayList<>();

    private String draftId = "";
    private Double latitude;
    private Double longitude;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup parent,
            @Nullable Bundle bundle
    ) {

        View root = inflater.inflate(
                R.layout.fragment_new_post,
                parent,
                false
        );

        prefs = requireContext().getSharedPreferences(
                "kchada_post_draft",
                Context.MODE_PRIVATE
        );

        title = root.findViewById(R.id.postTitle);
        description = root.findViewById(R.id.postDescription);
        price = root.findViewById(R.id.postPrice);
        url1 = root.findViewById(R.id.postImageUrl);
        url2 = root.findViewById(R.id.postImageUrl2);
        url3 = root.findViewById(R.id.postImageUrl3);
        category = root.findViewById(R.id.postCategory);
        condition = root.findViewById(R.id.postCondition);
        department = root.findViewById(R.id.postDepartment);

        image = root.findViewById(R.id.postImagePreview);
        hint = root.findViewById(R.id.postPhotoHint);
        indicator = root.findViewById(R.id.postImageIndicator);

        titleCount = root.findViewById(R.id.postTitleCount);
        descriptionCount = root.findViewById(
                R.id.postDescriptionCount
        );

        error = root.findViewById(R.id.postError);
        locationText = root.findViewById(R.id.postLocationText);
        progress = root.findViewById(R.id.postProgress);
        publish = root.findViewById(R.id.postPublish);

        condition.setAdapter(
                new ArrayAdapter<>(
                        requireContext(),
                        android.R.layout.simple_spinner_dropdown_item,
                        new String[]{"Nuevo", "Usado"}
                )
        );

        categoryValues.addAll(
                Arrays.asList(
                        "Electrónica",
                        "Hogar",
                        "Moda",
                        "Vehículos",
                        "Otros"
                )
        );

        departmentValues.addAll(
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

        configureSpinner(category, categoryValues, "");
        configureSpinner(department, departmentValues, "");

        attachCounter(title, titleCount, 100);
        attachCounter(description, descriptionCount, 300);

        root.findViewById(R.id.postPreviewButton)
                .setOnClickListener(v -> preview());

        root.findViewById(R.id.postRetryCatalogs)
                .setOnClickListener(v -> loadCatalogs());

        root.findViewById(R.id.postLocationButton)
                .setOnClickListener(v -> readLocation());

        root.findViewById(R.id.postSaveDraft)
                .setOnClickListener(v -> saveDraft());

        publish.setOnClickListener(v -> publish());

        restoreDraft();
        loadCatalogs();

        return root;
    }

    private void attachCounter(
            EditText input,
            TextView output,
            int max
    ) {

        input.addTextChangedListener(new TextWatcher() {

            @Override
            public void beforeTextChanged(
                    CharSequence s,
                    int start,
                    int count,
                    int after
            ) {
            }

            @Override
            public void onTextChanged(
                    CharSequence s,
                    int start,
                    int before,
                    int count
            ) {

                output.setText(
                        s.length() + "/" + max
                );
            }

            @Override
            public void afterTextChanged(
                    Editable editable
            ) {
            }
        });
    }

    private void configureSpinner(
            Spinner spinner,
            List<String> values,
            String selected
    ) {

        if (!isAdded()) {
            return;
        }

        ArrayAdapter<String> adapter =
                new ArrayAdapter<>(
                        requireContext(),
                        android.R.layout.simple_spinner_item,
                        values
                );

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        spinner.setAdapter(adapter);

        if (values.contains(selected)) {
            spinner.setSelection(
                    values.indexOf(selected)
            );
        }
    }

    private void loadCatalogs() {

        if (!isAdded()) {
            return;
        }

        categoriesCall = MarketplaceClient.api(
                requireContext()
        ).categories();

        categoriesCall.enqueue(
                new Callback<JsonArray>() {

                    @Override
                    public void onResponse(
                            @NonNull Call<JsonArray> call,
                            @NonNull Response<JsonArray> response
                    ) {

                        if (!ready()
                                || !response.isSuccessful()
                                || response.body() == null) {
                            return;
                        }

                        List<String> values = parse(
                                response.body()
                        );

                        if (values.isEmpty()) {
                            return;
                        }

                        String old = category.getSelectedItem() == null
                                ? ""
                                : category.getSelectedItem().toString();

                        categoryValues.clear();
                        categoryValues.addAll(values);

                        configureSpinner(
                                category,
                                categoryValues,
                                old
                        );
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<JsonArray> call,
                            @NonNull Throwable t
                    ) {
                    }
                }
        );

        departmentsCall = MarketplaceClient.api(
                requireContext()
        ).departments();

        departmentsCall.enqueue(
                new Callback<JsonArray>() {

                    @Override
                    public void onResponse(
                            @NonNull Call<JsonArray> call,
                            @NonNull Response<JsonArray> response
                    ) {

                        if (!ready()
                                || !response.isSuccessful()
                                || response.body() == null) {
                            return;
                        }

                        List<String> values = parse(
                                response.body()
                        );

                        if (values.isEmpty()) {
                            return;
                        }

                        String old = department.getSelectedItem() == null
                                ? ""
                                : department.getSelectedItem().toString();

                        departmentValues.clear();
                        departmentValues.addAll(values);

                        configureSpinner(
                                department,
                                departmentValues,
                                old
                        );
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<JsonArray> call,
                            @NonNull Throwable t
                    ) {
                    }
                }
        );
    }

    private List<String> parse(JsonArray array) {

        List<String> values = new ArrayList<>();

        for (JsonElement el : array) {

            String value = "";

            if (el.isJsonPrimitive()) {

                value = el.getAsString();

            } else if (el.isJsonObject()) {

                JsonObject data = el.getAsJsonObject();

                for (String key : new String[]{
                        "name",
                        "label",
                        "value"
                }) {

                    if (data.has(key)
                            && data.get(key).isJsonPrimitive()) {

                        value = data.get(key).getAsString();
                        break;
                    }
                }
            }

            value = value.trim();

            if (!value.isEmpty()
                    && !values.contains(value)) {

                values.add(value);
            }
        }

        return values;
    }

    private boolean https(String value) {

        if (value.length() > 700) {
            return false;
        }

        try {

            Uri uri = Uri.parse(value);

            return "https".equalsIgnoreCase(
                    uri.getScheme()
            )
                    && uri.getHost() != null
                    && !uri.getHost().isBlank()
                    && uri.getUserInfo() == null;

        } catch (Exception e) {
            return false;
        }
    }

    private List<String> images() {

        List<String> urls = new ArrayList<>();

        for (EditText input : new EditText[]{
                url1,
                url2,
                url3
        }) {

            String url = input.getText()
                    .toString()
                    .trim();

            if (url.isEmpty()) {
                continue;
            }

            if (!https(url) || urls.contains(url)) {

                input.setError(
                        "URL HTTPS inválida o repetida"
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

        if (urls.isEmpty()) {

            image.setVisibility(View.GONE);

            hint.setText(
                    "Puedes publicar sin fotografías."
            );

            indicator.setText("0/3 fotografías");
            return;
        }

        image.setVisibility(View.VISIBLE);

        hint.setText(
                "Desliza la imagen a los lados para ver las fotografías."
        );

        indicator.setText(
                urls.size() + "/3 fotografías añadidas"
        );

        PostPhotoCarousel.bind(
                image,
                null,
                null,
                urls,
                null
        );
    }

    private void publish() {

        if (!ready() || sending) {
            return;
        }

        String titleText = title.getText()
                .toString()
                .trim();

        String descriptionText = description.getText()
                .toString()
                .trim();

        if (titleText.isEmpty()
                || descriptionText.isEmpty()) {

            showError(
                    "Escribe el título y la descripción del producto."
            );
            return;
        }

        double cost;

        try {

            cost = Double.parseDouble(
                    price.getText().toString().trim()
            );

            if (!Double.isFinite(cost)
                    || cost < 0
                    || cost > 9999999) {

                throw new NumberFormatException();
            }

        } catch (Exception e) {

            price.setError(
                    "Introduce un precio válido"
            );
            return;
        }

        List<String> urls = images();

        if (urls == null) {
            return;
        }

        if (category.getSelectedItem() == null
                || department.getSelectedItem() == null) {

            showError(
                    "Selecciona categoría y departamento."
            );
            return;
        }

        JsonObject request = new JsonObject();

        if (draftId.isBlank()) {
            draftId = UUID.randomUUID().toString();
        }

        request.addProperty("id", draftId);
        request.addProperty("title", titleText);
        request.addProperty("description", descriptionText);
        request.addProperty("price", cost);
        request.addProperty(
                "category",
                category.getSelectedItem().toString()
        );

        request.addProperty(
                "condition",
                condition.getSelectedItemPosition() == 1
                        ? "USED"
                        : "NEW"
        );

        request.addProperty(
                "department",
                department.getSelectedItem().toString()
        );

        request.addProperty(
                "imageUrl",
                urls.isEmpty() ? "" : urls.get(0)
        );

        JsonArray array = new JsonArray();

        for (String url : urls) {
            array.add(url);
        }

        request.add("imageUrls", array);

        if (latitude != null && longitude != null) {

            request.addProperty(
                    "latitude",
                    latitude
            );

            request.addProperty(
                    "longitude",
                    longitude
            );
        }

        boolean stored = new PendingPostStore(requireContext()).enqueue(request);

        if (!stored) {
            showError("No se pudo guardar la publicación pendiente. Inicia sesión e inténtalo de nuevo.");
            return;
        }

        prefs.edit().clear().apply();
        draftId = "";
        clear();

        Toast.makeText(
                requireContext(),
                "Publicación pendiente de sincronización",
                Toast.LENGTH_LONG
        ).show();

        if (requireActivity() instanceof MainActivity) {
            ((MainActivity) requireActivity()).openHome();
        }
    }

    private void clear() {

        title.setText("");
        description.setText("");
        price.setText("");

        url1.setText("");
        url2.setText("");
        url3.setText("");

        category.setSelection(0);
        condition.setSelection(0);
        department.setSelection(0);

        image.setVisibility(View.GONE);
        indicator.setText("0/3 fotografías");
        latitude = null;
        longitude = null;
        locationText.setText("Ubicación precisa opcional. No se compartirá si no la seleccionas.");

        hint.setText(
                "Agrega hasta tres enlaces HTTPS."
        );
    }

    private void saveDraft() {

        if (draftId.isBlank()) {
            draftId = UUID.randomUUID().toString();
        }

        prefs.edit()
                .putString("id", draftId)
                .putString(
                        "title",
                        title.getText().toString()
                )
                .putString(
                        "description",
                        description.getText().toString()
                )
                .putString(
                        "price",
                        price.getText().toString()
                )
                .putString(
                        "url1",
                        url1.getText().toString()
                )
                .putString(
                        "url2",
                        url2.getText().toString()
                )
                .putString(
                        "url3",
                        url3.getText().toString()
                )
                .putString(
                        "category",
                        category.getSelectedItem() == null
                                ? ""
                                : category.getSelectedItem().toString()
                )
                .putString(
                        "department",
                        department.getSelectedItem() == null
                                ? ""
                                : department.getSelectedItem().toString()
                )
                .putInt(
                        "condition",
                        condition.getSelectedItemPosition()
                )
                .apply();

        Toast.makeText(
                requireContext(),
                "Borrador guardado en el dispositivo",
                Toast.LENGTH_SHORT
        ).show();
    }

    private void restoreDraft() {

        draftId = prefs.getString("id", "");

        title.setText(
                prefs.getString("title", "")
        );

        description.setText(
                prefs.getString("description", "")
        );

        price.setText(
                prefs.getString("price", "")
        );

        url1.setText(
                prefs.getString("url1", "")
        );

        url2.setText(
                prefs.getString("url2", "")
        );

        url3.setText(
                prefs.getString("url3", "")
        );

        condition.setSelection(
                prefs.getInt("condition", 0)
        );

        String savedCategory = prefs.getString(
                "category",
                ""
        );

        String savedDepartment = prefs.getString(
                "department",
                ""
        );

        if (categoryValues.contains(savedCategory)) {

            category.setSelection(
                    categoryValues.indexOf(savedCategory)
            );
        }

        if (departmentValues.contains(savedDepartment)) {

            department.setSelection(
                    departmentValues.indexOf(savedDepartment)
            );
        }

        preview();
    }

    private void readLocation() {

        if (!ready()) {
            return;
        }

        Context context = requireContext();

        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
        ) != PackageManager.PERMISSION_GRANTED
                && ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
        ) != PackageManager.PERMISSION_GRANTED) {

            locationText.setText(
                    "Permite el acceso a ubicación desde los ajustes de Android si deseas usarla."
            );
            return;
        }

        try {

            LocationManager manager =
                    (LocationManager) context.getSystemService(
                            Context.LOCATION_SERVICE
                    );

            Location location = manager == null
                    ? null
                    : manager.getLastKnownLocation(
                    LocationManager.NETWORK_PROVIDER
            );

            if (location == null && manager != null) {

                location = manager.getLastKnownLocation(
                        LocationManager.GPS_PROVIDER
                );
            }

            if (location == null) {

                locationText.setText(
                        "No se encontró una ubicación reciente."
                );
                return;
            }

            latitude = location.getLatitude();
            longitude = location.getLongitude();

            locationText.setText(
                    "Ubicación del dispositivo obtenida"
            );

        } catch (SecurityException e) {

            locationText.setText(
                    "No hay permiso para consultar la ubicación."
            );
        }
    }

    private void showError(String text) {

        error.setText(text);
        error.setVisibility(View.VISIBLE);
    }

    private boolean ready() {

        return isAdded() && getView() != null;
    }

    @Override
    public void onDestroyView() {

        if (categoriesCall != null) {
            categoriesCall.cancel();
        }

        if (departmentsCall != null) {
            departmentsCall.cancel();
        }

        if (publishCall != null) {
            publishCall.cancel();
        }

        super.onDestroyView();
    }
}

