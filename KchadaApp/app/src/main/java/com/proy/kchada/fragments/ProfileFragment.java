package com.proy.kchada.fragments;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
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

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.proy.kchada.R;
import com.proy.kchada.activities.PostDetailActivity;
import com.proy.kchada.marketplace.FriendlyError;
import com.proy.kchada.marketplace.MarketplaceClient;
import com.proy.kchada.profile.ProfilePostsAdapter;
import com.proy.kchada.utils.AutoRefresh;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ProfileFragment extends Fragment {
    private boolean loading = false;
    private final com.proy.kchada.offline.OfflineEvents.Listener offlineListener = path -> {
        if (viewReady() && !loading
                && (path.equals("network-connected") || path.equals("/api/profile/me"))) loadMe();
    };

    private TextView initial;
    private TextView name;
    private TextView email;
    private TextView department;
    private TextView bio;
    private TextView postsCount;
    private TextView followers;
    private TextView following;
    private TextView state;

    private ImageView photo;
    private Button edit;
    private ProgressBar progress;
    private RecyclerView postsList;

    private ProfilePostsAdapter postsAdapter;

    private JsonObject current;
    private AlertDialog dialog;

    private final AutoRefresh offlineRefresh = new AutoRefresh(
            () -> { if (viewReady() && !loading) loadMe(); }, 20000L);

    private Call<JsonObject> meCall;
    private Call<JsonObject> profileCall;
    private Call<JsonArray> postsCall;
    private Call<JsonArray> departmentsCall;
    private Call<JsonObject> updateCall;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {

        View root = inflater.inflate(
                R.layout.fragment_profile,
                container,
                false
        );

        initial = root.findViewById(R.id.profileInitial);
        name = root.findViewById(R.id.profileName);
        email = root.findViewById(R.id.profileEmail);
        department = root.findViewById(R.id.profileDepartment);
        bio = root.findViewById(R.id.profileBio);
        postsCount = root.findViewById(R.id.profilePostsCount);
        followers = root.findViewById(R.id.profileFollowers);
        following = root.findViewById(R.id.profileFollowing);
        state = root.findViewById(R.id.profileState);

        photo = root.findViewById(R.id.profilePhoto);
        edit = root.findViewById(R.id.profileEdit);
        progress = root.findViewById(R.id.profileProgress);
        postsList = root.findViewById(R.id.profilePostsList);

        postsAdapter = new ProfilePostsAdapter(postId -> {

            Intent intent = new Intent(
                    requireContext(),
                    PostDetailActivity.class
            );

            intent.putExtra(
                    PostDetailActivity.EXTRA_POST_ID,
                    postId
            );

            startActivity(intent);
        });

        postsList.setLayoutManager(
                new LinearLayoutManager(requireContext())
        );

        postsList.setNestedScrollingEnabled(false);
        postsList.setAdapter(postsAdapter);

        edit.setEnabled(false);
        edit.setOnClickListener(v -> openEditor());

        return root;
    }

    @Override
    public void onResume() {

        super.onResume();
        com.proy.kchada.offline.OfflineEvents.register(offlineListener);

        if (viewReady() && !loading) {
            loadMe();
        }
        offlineRefresh.start();
    }

    @Override
    public void onPause() {
        com.proy.kchada.offline.OfflineEvents.unregister(offlineListener);
        offlineRefresh.stop();
        super.onPause();
    }

    private boolean viewReady() {

        return isAdded() && getView() != null;
    }

    private String get(
            JsonObject data,
            String key
    ) {

        try {

            if (data != null
                    && data.has(key)
                    && !data.get(key).isJsonNull()) {

                return data.get(key).getAsString();
            }

        } catch (Exception ignored) {
        }

        return "";
    }

    private void showState(String message) {

        if (!viewReady()) {
            return;
        }

        state.setText(message);
        state.setVisibility(View.VISIBLE);
    }

    private void hideState() {

        if (viewReady()) {
            state.setVisibility(View.GONE);
        }
    }

    private void loadMe() {

        if (!viewReady() || loading) {
            return;
        }

        loading = true;

        progress.setVisibility(View.VISIBLE);
        edit.setEnabled(false);
        hideState();

        meCall = MarketplaceClient.api(
                requireContext()
        ).myProfile();

        meCall.enqueue(new Callback<JsonObject>() {

            @Override
            public void onResponse(
                    @NonNull Call<JsonObject> call,
                    @NonNull Response<JsonObject> response
            ) {

                if (!viewReady() || call.isCanceled()) {
                    return;
                }

                if (!response.isSuccessful()
                        || response.body() == null) {

                    finishLoading(
                            FriendlyError.fromResponse(response)
                    );

                    return;
                }

                JsonObject data = response.body();

                String userId = get(data, "userId");

                if (userId.isBlank()) {
                    userId = get(data, "id");
                }

                if (userId.isBlank()) {

                    finishLoading(
                            "No pudimos identificar tu cuenta."
                    );

                    return;
                }

                loadFullProfile(userId);
            }

            @Override
            public void onFailure(
                    @NonNull Call<JsonObject> call,
                    @NonNull Throwable error
            ) {

                if (!call.isCanceled()) {
                    finishLoading(
                            FriendlyError.fromThrowable(error)
                    );
                }
            }
        });
    }

    private void loadFullProfile(String userId) {

        if (!viewReady()) {
            return;
        }

        profileCall = MarketplaceClient.api(
                requireContext()
        ).profileView(userId);

        profileCall.enqueue(new Callback<JsonObject>() {

            @Override
            public void onResponse(
                    @NonNull Call<JsonObject> call,
                    @NonNull Response<JsonObject> response
            ) {

                if (!viewReady() || call.isCanceled()) {
                    return;
                }

                if (!response.isSuccessful()
                        || response.body() == null) {

                    finishLoading(
                            FriendlyError.fromResponse(response)
                    );

                    return;
                }

                current = response.body();

                applyProfile(current);

                edit.setEnabled(true);

                loadPosts(userId);
            }

            @Override
            public void onFailure(
                    @NonNull Call<JsonObject> call,
                    @NonNull Throwable error
            ) {

                if (!call.isCanceled()) {
                    finishLoading(
                            FriendlyError.fromThrowable(error)
                    );
                }
            }
        });
    }

    private void applyProfile(JsonObject data) {

        String fullName = get(data, "fullName").trim();

        if (fullName.isBlank()) {
            fullName = "Usuario Kchada";
        }

        name.setText(fullName);

        initial.setText(
                fullName.substring(0, 1)
                        .toUpperCase(Locale.ROOT)
        );

        String photoUrl = get(data, "photoUrl");

        if (isHttpsUrl(photoUrl)) {

            photo.setVisibility(View.VISIBLE);

            Glide.with(this)
                    .load(photoUrl)
                    .circleCrop()
                    .into(photo);

        } else {

            Glide.with(this).clear(photo);
            photo.setVisibility(View.GONE);
        }

        String emailText = get(data, "email");

        email.setText(emailText);

        email.setVisibility(
                emailText.isBlank()
                        ? View.GONE
                        : View.VISIBLE
        );

        String departmentText = get(data, "department");

        department.setText(
                departmentText.isBlank()
                        ? "Departamento no configurado"
                        : departmentText
        );

        String bioText = get(data, "bio");

        bio.setText(
                bioText.isBlank()
                        ? "Agrega una biografía para presentarte."
                        : bioText
        );

        postsCount.setText(getCount(data, "postsCount"));
        followers.setText(getCount(data, "followersCount"));
        following.setText(getCount(data, "followingCount"));
    }

    private String getCount(
            JsonObject data,
            String key
    ) {

        String result = get(data, key);

        return result.isBlank() ? "0" : result;
    }

    private void loadPosts(String userId) {

        if (!viewReady()) {
            return;
        }

        postsCall = MarketplaceClient.api(
                requireContext()
        ).profilePosts(userId);

        postsCall.enqueue(new Callback<JsonArray>() {

            @Override
            public void onResponse(
                    @NonNull Call<JsonArray> call,
                    @NonNull Response<JsonArray> response
            ) {

                if (!viewReady() || call.isCanceled()) {
                    return;
                }

                if (!response.isSuccessful()
                        || response.body() == null) {

                    finishLoading(
                            FriendlyError.fromResponse(response)
                    );

                    return;
                }

                List<JsonObject> items = new ArrayList<>();

                for (JsonElement element : response.body()) {

                    if (element.isJsonObject()) {
                        items.add(element.getAsJsonObject());
                    }
                }

                postsAdapter.setItems(items);
                postsCount.setText(String.valueOf(items.size()));

                finishLoading(
                        items.isEmpty()
                                ? "Todavía no tienes publicaciones."
                                : null
                );
            }

            @Override
            public void onFailure(
                    @NonNull Call<JsonArray> call,
                    @NonNull Throwable error
            ) {

                if (!call.isCanceled()) {
                    finishLoading(
                            FriendlyError.fromThrowable(error)
                    );
                }
            }
        });
    }

    private void finishLoading(String error) {

        if (!viewReady()) {
            return;
        }

        loading = false;
        progress.setVisibility(View.GONE);

        if (error == null) {
            hideState();
        } else {
            showState(error);
        }
    }

    private boolean isHttpsUrl(String value) {

        if (value == null || value.trim().isEmpty()) {
            return false;
        }

        try {

            Uri uri = Uri.parse(value.trim());

            return "https".equalsIgnoreCase(uri.getScheme())
                    && uri.getHost() != null
                    && !uri.getHost().isBlank()
                    && uri.getUserInfo() == null;

        } catch (Exception ignored) {
            return false;
        }
    }

    private void openEditor() {

        if (!viewReady() || current == null) {
            return;
        }

        View content = LayoutInflater
                .from(requireContext())
                .inflate(
                        R.layout.dialog_edit_profile,
                        null,
                        false
                );

        EditText inputName = content.findViewById(
                R.id.editProfileName
        );

        EditText inputBio = content.findViewById(
                R.id.editProfileBio
        );

        EditText inputPhoto = content.findViewById(
                R.id.editProfilePhoto
        );

        Spinner inputDepartment = content.findViewById(
                R.id.editProfileDepartment
        );

        ImageView preview = content.findViewById(
                R.id.editProfilePreview
        );

        Button previewButton = content.findViewById(
                R.id.editProfilePreviewButton
        );

        ProgressBar saveProgress = content.findViewById(
                R.id.editProfileProgress
        );

        TextView error = content.findViewById(
                R.id.editProfileError
        );

        inputName.setText(get(current, "fullName"));
        inputBio.setText(get(current, "bio"));
        inputPhoto.setText(get(current, "photoUrl"));

        showPreview(
                preview,
                get(current, "photoUrl")
        );

        previewButton.setOnClickListener(v -> {

            String url = inputPhoto.getText()
                    .toString()
                    .trim();

            if (!url.isBlank() && !isHttpsUrl(url)) {

                inputPhoto.setError(
                        "Introduce una URL HTTPS válida."
                );

                return;
            }

            showPreview(preview, url);
        });

        String currentDepartment = get(
                current,
                "department"
        );

        List<String> initialDepartments =
                new ArrayList<>();

        if (!currentDepartment.isBlank()) {
            initialDepartments.add(currentDepartment);
        }

        if (initialDepartments.isEmpty()) {
            initialDepartments.add(
                    "Cargando departamentos..."
            );
        }

        setDepartments(
                inputDepartment,
                initialDepartments,
                currentDepartment
        );

        dialog = new AlertDialog.Builder(
                requireContext()
        )
                .setView(content)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Guardar", null)
                .create();

        dialog.setOnShowListener(unused -> {

            Button save = dialog.getButton(
                    AlertDialog.BUTTON_POSITIVE
            );

            save.setOnClickListener(v -> {

                String newName = inputName
                        .getText()
                        .toString()
                        .trim();

                String newBio = inputBio
                        .getText()
                        .toString()
                        .trim();

                String newPhoto = inputPhoto
                        .getText()
                        .toString()
                        .trim();

                Object selected =
                        inputDepartment.getSelectedItem();

                String newDepartment = selected == null
                        ? ""
                        : selected.toString().trim();

                if (newName.isBlank()
                        || newName.length() > 100) {

                    inputName.setError(
                            "El nombre debe tener entre 1 y 100 caracteres."
                    );

                    return;
                }

                if (newBio.length() > 250) {

                    inputBio.setError(
                            "La biografía no puede superar 250 caracteres."
                    );

                    return;
                }

                if (newPhoto.length() > 700
                        || (!newPhoto.isBlank()
                        && !isHttpsUrl(newPhoto))) {

                    inputPhoto.setError(
                            "Introduce una URL HTTPS válida de hasta 700 caracteres."
                    );

                    return;
                }

                if (newDepartment.isBlank()
                        || "Cargando departamentos..."
                        .equals(newDepartment)) {

                    error.setText(
                            "Selecciona un departamento."
                    );

                    error.setVisibility(View.VISIBLE);
                    return;
                }

                JsonObject changes = new JsonObject();

                changes.addProperty(
                        "fullName",
                        newName
                );

                changes.addProperty(
                        "bio",
                        newBio
                );

                changes.addProperty(
                        "department",
                        newDepartment
                );

                changes.addProperty(
                        "photoUrl",
                        newPhoto
                );

                save.setEnabled(false);
                saveProgress.setVisibility(View.VISIBLE);
                error.setVisibility(View.GONE);

                saveChanges(
                        changes,
                        save,
                        saveProgress,
                        error
                );
            });
        });

        dialog.show();

        loadDepartments(
                inputDepartment,
                currentDepartment,
                error
        );
    }

    private void showPreview(
            ImageView preview,
            String photoUrl
    ) {

        if (!viewReady()) {
            return;
        }

        if (isHttpsUrl(photoUrl)) {

            Glide.with(this)
                    .load(photoUrl)
                    .circleCrop()
                    .placeholder(
                            R.drawable.bg_profile_avatar
                    )
                    .error(
                            R.drawable.bg_profile_avatar
                    )
                    .into(preview);

        } else {

            Glide.with(this).clear(preview);

            preview.setImageResource(
                    R.drawable.bg_profile_avatar
            );
        }
    }

    private void setDepartments(
            Spinner spinner,
            List<String> values,
            String selected
    ) {

        if (!viewReady()) {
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

        int position = values.indexOf(selected);

        if (position >= 0) {
            spinner.setSelection(position);
        }
    }

    private void loadDepartments(
            Spinner spinner,
            String selected,
            TextView error
    ) {

        if (!dialogReady()) {
            return;
        }

        departmentsCall = MarketplaceClient.api(
                requireContext()
        ).departments();

        departmentsCall.enqueue(new Callback<JsonArray>() {

            @Override
            public void onResponse(
                    @NonNull Call<JsonArray> call,
                    @NonNull Response<JsonArray> response
            ) {

                if (!dialogReady() || call.isCanceled()) {
                    return;
                }

                if (!response.isSuccessful()
                        || response.body() == null) {

                    showDepartmentError(error);
                    return;
                }

                List<String> values = new ArrayList<>();

                for (JsonElement element : response.body()) {

                    if (element.isJsonPrimitive()) {

                        String value = element
                                .getAsString()
                                .trim();

                        if (!value.isBlank()
                                && !values.contains(value)) {

                            values.add(value);
                        }
                    }
                }

                if (!selected.isBlank()
                        && !values.contains(selected)) {

                    values.add(0, selected);
                }

                if (values.isEmpty()) {

                    showDepartmentError(error);
                    return;
                }

                setDepartments(
                        spinner,
                        values,
                        selected
                );
            }

            @Override
            public void onFailure(
                    @NonNull Call<JsonArray> call,
                    @NonNull Throwable throwable
            ) {

                if (dialogReady() && !call.isCanceled()) {
                    showDepartmentError(error);
                }
            }
        });
    }

    private void showDepartmentError(TextView error) {
        if (!dialogReady()) return;
        List<String> values = new ArrayList<>(java.util.Arrays.asList(
                "Ahuachapán", "Cabañas", "Chalatenango", "Cuscatlán",
                "La Libertad", "La Paz", "La Unión", "Morazán", "San Miguel",
                "San Salvador", "San Vicente", "Santa Ana", "Sonsonate", "Usulután"));
        String previous = current == null ? "" : get(current, "department");
        if (!previous.isBlank() && !values.contains(previous)) values.add(0, previous);
        Spinner spinner = dialog.findViewById(R.id.editProfileDepartment);
        if (spinner != null) setDepartments(spinner, values, previous);
        error.setVisibility(View.GONE);
    }

    private boolean dialogReady() {

        return viewReady()
                && dialog != null
                && dialog.isShowing();
    }

    private void saveChanges(
            JsonObject changes,
            Button save,
            ProgressBar saveProgress,
            TextView error
    ) {

        if (!dialogReady()) {
            return;
        }

        updateCall = MarketplaceClient.api(
                requireContext()
        ).editProfile(changes);

        updateCall.enqueue(new Callback<JsonObject>() {

            @Override
            public void onResponse(
                    @NonNull Call<JsonObject> call,
                    @NonNull Response<JsonObject> response
            ) {

                if (!dialogReady() || call.isCanceled()) {
                    return;
                }

                if (!response.isSuccessful()) {

                    saveError(
                            error,
                            saveProgress,
                            save,
                            FriendlyError.fromResponse(response)
                    );

                    return;
                }

                boolean pending = "true".equalsIgnoreCase(
                        response.headers().get("X-Kchada-Queued"));
                dialog.dismiss();
                loading = false;
                if (pending) {
                    if (current == null) current = new JsonObject();
                    for (java.util.Map.Entry<String, JsonElement> field : changes.entrySet()) {
                        current.add(field.getKey(), field.getValue());
                    }
                    applyProfile(current);
                    finishLoading("Cambios guardados localmente · pendientes de sincronización");
                } else {
                    current = null;
                    loadMe();
                }
            }

            @Override
            public void onFailure(
                    @NonNull Call<JsonObject> call,
                    @NonNull Throwable throwable
            ) {

                if (!call.isCanceled()) {

                    saveError(
                            error,
                            saveProgress,
                            save,
                            FriendlyError.fromThrowable(throwable)
                    );
                }
            }
        });
    }

    private void saveError(
            TextView error,
            ProgressBar saveProgress,
            Button save,
            String message
    ) {

        if (!dialogReady()) {
            return;
        }

        saveProgress.setVisibility(View.GONE);
        save.setEnabled(true);

        error.setText(message);
        error.setVisibility(View.VISIBLE);
    }

    @Override
    public void onDestroyView() {

        if (meCall != null) {
            meCall.cancel();
        }

        if (profileCall != null) {
            profileCall.cancel();
        }

        if (postsCall != null) {
            postsCall.cancel();
        }

        if (departmentsCall != null) {
            departmentsCall.cancel();
        }

        if (updateCall != null) {
            updateCall.cancel();
        }

        if (dialog != null) {
            dialog.dismiss();
            dialog = null;
        }

        current = null;
        loading = false;

        super.onDestroyView();
    }
}