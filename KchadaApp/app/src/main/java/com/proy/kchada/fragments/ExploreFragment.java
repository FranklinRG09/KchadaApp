package com.proy.kchada.fragments;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.proy.kchada.R;
import com.proy.kchada.marketplace.MarketplaceClient;
import com.proy.kchada.marketplace.PostAdapter;
import com.proy.kchada.marketplace.PostItem;
import com.proy.kchada.offline.NetworkState;
import com.proy.kchada.offline.OfflineSnapshotStore;
import com.proy.kchada.offline.PendingPostStore;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ExploreFragment extends Fragment {
    private final com.proy.kchada.offline.OfflineEvents.Listener offlineListener = path -> {
        if (isAdded() && getView() != null && (path.equals("network-connected")
                || path.equals("posts-synced"))) fetch();
    };
    private final List<PostItem> results = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable delayedSearch = this::fetch;
    private PostAdapter adapter;
    private Spinner categorySpinner;
    private Spinner departmentSpinner;
    private EditText search;
    private TextView status;
    private Call<JsonArray> query;
    private int generation;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup parent, @Nullable Bundle saved) {
        View root = inflater.inflate(R.layout.fragment_kchada_explore, parent, false);
        search = root.findViewById(R.id.exploreSearch);
        categorySpinner = root.findViewById(R.id.exploreCategories);
        departmentSpinner = root.findViewById(R.id.exploreDepartments);
        status = root.findViewById(R.id.exploreStatus);
        RecyclerView list = root.findViewById(R.id.exploreResults);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setNestedScrollingEnabled(false);
        adapter = new PostAdapter(requireContext());
        list.setAdapter(adapter);
        setSpinner(categorySpinner, new String[]{"Todas las categorías", "Tecnología", "Vehículos", "Moda", "Hogar", "Electrodomésticos", "Deportes", "Videojuegos", "Belleza", "Herramientas", "Mascotas", "Libros"});
        setSpinner(departmentSpinner, new String[]{"Todos los departamentos", "Ahuachapán", "Cabañas", "Chalatenango", "Cuscatlán", "La Libertad", "La Paz", "La Unión", "Morazán", "San Miguel", "San Salvador", "San Vicente", "Santa Ana", "Sonsonate", "Usulután"});
        root.findViewById(R.id.exploreApply).setOnClickListener(v -> fetch());
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { scheduleSearch(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        search.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                fetch();
                return true;
            }
            return false;
        });
        AdapterView.OnItemSelectedListener filterListener = new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) { scheduleSearch(); }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        };
        categorySpinner.setOnItemSelectedListener(filterListener);
        departmentSpinner.setOnItemSelectedListener(filterListener);
        restoreLocal();
        loadCatalogs();
        scheduleSearch();
        return root;
    }

    private void setSpinner(Spinner spinner, String[] values) {
        ArrayAdapter<String> source = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_item, values);
        source.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(source);
    }

    private void loadCatalogs() {
        loadCatalog(true);
        loadCatalog(false);
    }

    private void loadCatalog(boolean categories) {
        Call<JsonArray> call = categories ? MarketplaceClient.api(requireContext()).categories()
                : MarketplaceClient.api(requireContext()).departments();
        call.enqueue(new Callback<JsonArray>() {
            @Override
            public void onResponse(@NonNull Call<JsonArray> call, @NonNull Response<JsonArray> response) {
                if (!isAdded() || getView() == null || !response.isSuccessful() || response.body() == null) return;
                Spinner target = categories ? categorySpinner : departmentSpinner;
                String selected = target.getSelectedItemPosition() > 0
                        ? String.valueOf(target.getSelectedItem()) : "";
                List<String> options = new ArrayList<>();
                options.add(categories ? "Todas las categorías" : "Todos los departamentos");
                for (JsonElement item : response.body()) {
                    if (item.isJsonPrimitive()) {
                        String value = item.getAsString().trim();
                        if (!value.isBlank() && !options.contains(value)) options.add(value);
                    }
                }
                if (options.size() < 2) return;
                if (!selected.isBlank() && !options.contains(selected)) options.add(selected);
                setSpinner(target, options.toArray(new String[0]));
                for (int i = 1; i < options.size(); i++) {
                    if (options.get(i).equalsIgnoreCase(selected)) {
                        target.setSelection(i);
                        break;
                    }
                }
            }
            @Override public void onFailure(@NonNull Call<JsonArray> call, @NonNull Throwable error) {}
        });
    }

    private void scheduleSearch() {
        handler.removeCallbacks(delayedSearch);
        handler.postDelayed(delayedSearch, 380L);
        if (results.isEmpty() || !NetworkState.hasNetwork(requireContext())) restoreLocal();
        else renderMatches();
    }

    private void fetch() {
        if (!isAdded() || getView() == null) return;
        handler.removeCallbacks(delayedSearch);
        int version = ++generation;
        if (query != null) query.cancel();
        if (!NetworkState.hasNetwork(requireContext())) {
            restoreLocal();
            return;
        }
        String category = selected(categorySpinner);
        String department = selected(departmentSpinner);
        String phrase = search.getText().toString().trim();
        status.setText("Buscando publicaciones...");
        query = MarketplaceClient.api(requireContext()).explore(category, department, phrase, 500);
        query.enqueue(new Callback<JsonArray>() {
            @Override
            public void onResponse(@NonNull Call<JsonArray> call, @NonNull Response<JsonArray> response) {
                if (!isAdded() || getView() == null || call.isCanceled() || version != generation) return;
                if (!response.isSuccessful() || response.body() == null) {
                    restoreLocal();
                    return;
                }
                if ("true".equalsIgnoreCase(response.headers().get("X-Kchada-Offline"))) {
                    restoreLocal();
                    return;
                }
                results.clear();
                for (JsonElement element : response.body()) {
                    if (element.isJsonObject()) results.add(new PostItem(element.getAsJsonObject()));
                }
                renderMatches();
            }
            @Override
            public void onFailure(@NonNull Call<JsonArray> call, @NonNull Throwable error) {
                if (isAdded() && getView() != null && !call.isCanceled() && version == generation) restoreLocal();
            }
        });
    }

    private static String selected(Spinner spinner) {
        return spinner == null || spinner.getSelectedItemPosition() == 0 || spinner.getSelectedItem() == null
                ? null : String.valueOf(spinner.getSelectedItem());
    }

    private void restoreLocal() {
        if (!isAdded() || adapter == null || getView() == null) return;
        OfflineSnapshotStore snapshots = new OfflineSnapshotStore(requireContext());
        Map<String, PostItem> unique = new LinkedHashMap<>();
        for (PostItem item : results) unique.put(item.id, item);
        for (JsonElement entry : snapshots.home()) {
            if (entry.isJsonObject()) {
                PostItem post = new PostItem(entry.getAsJsonObject());
                if (!post.id.isBlank() && !snapshots.isDeleted(post.id)) unique.putIfAbsent(post.id, post);
            }
        }
        for (JsonObject entry : new PendingPostStore(requireContext()).pendingPosts()) {
            PostItem post = new PostItem(entry);
            if (!post.id.isBlank()) unique.putIfAbsent(post.id, post);
        }
        results.clear();
        results.addAll(unique.values());
        renderMatches();
    }

    private void renderMatches() {
        if (adapter == null || status == null || search == null) return;
        String phrase = normalize(search.getText().toString());
        String[] terms = phrase.isBlank() ? new String[0] : phrase.split("\\s+");
        String category = selected(categorySpinner);
        String department = selected(departmentSpinner);
        List<PostItem> matched = new ArrayList<>();
        for (PostItem post : results) {
            if (category != null && !normalize(category).equals(normalize(post.category))) continue;
            if (department != null && !normalize(department).equals(normalize(post.department))) continue;
            String content = normalize(post.title + " " + post.description + " " + post.category + " " + post.department);
            boolean valid = true;
            for (String term : terms) {
                if (!content.contains(term)) {
                    valid = false;
                    break;
                }
            }
            if (valid) matched.add(post);
        }
        matched.sort((a,b) -> Integer.compare(score(b.title, phrase), score(a.title, phrase)));
        adapter.replace(matched);
        status.setText(matched.isEmpty() ? "No se encontraron productos con esos filtros."
                : matched.size() + (matched.size() == 1 ? " producto encontrado" : " productos encontrados")
                + (!NetworkState.hasNetwork(requireContext()) ? " · resultados locales" : ""));
    }

    private static int score(String title, String phrase) {
        if (phrase.isBlank()) return 0;
        String value = normalize(title);
        return value.equals(phrase) ? 4 : value.startsWith(phrase) ? 3 : value.contains(phrase) ? 2 : 1;
    }

    private static String normalize(String raw) {
        String value = Normalizer.normalize(raw == null ? "" : raw.toLowerCase(Locale.ROOT).trim(), Normalizer.Form.NFD);
        return value.replaceAll("\\p{M}+", "").replaceAll("\\s+", " ");
    }

    @Override
    public void onResume() {
        super.onResume();
        com.proy.kchada.offline.OfflineEvents.register(offlineListener);
        scheduleSearch();
    }

    @Override
    public void onPause() {
        com.proy.kchada.offline.OfflineEvents.unregister(offlineListener);
        super.onPause();
    }

    @Override
    public void onDestroyView() {
        generation++;
        handler.removeCallbacks(delayedSearch);
        if (query != null) query.cancel();
        adapter = null;
        categorySpinner = null;
        departmentSpinner = null;
        search = null;
        status = null;
        super.onDestroyView();
    }
}
