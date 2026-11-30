package com.proy.kchada.fragments;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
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
import com.proy.kchada.R;
import com.proy.kchada.marketplace.MarketplaceClient;
import com.proy.kchada.marketplace.PostAdapter;
import com.proy.kchada.marketplace.PostItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import com.proy.kchada.marketplace.FriendlyError;
import com.proy.kchada.utils.AutoRefresh;

public class ExploreFragment extends Fragment {
    private final List<PostItem> results = new ArrayList<>();
    private PostAdapter adapter;
    private Spinner categorySpinner, departmentSpinner;
    private EditText search;
    private TextView status;
    private Call<JsonArray> query;
    private final AutoRefresh offlineRefresh = new AutoRefresh(
            () -> { if (isAdded() && getView() != null) fetch(); }, 20000L);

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
        adapter = new PostAdapter(requireContext());
        list.setAdapter(adapter);
        setSpinner(categorySpinner, new String[]{"Todas las categorías", "Tecnología", "Electrónica", "Hogar", "Ropa", "Belleza", "Deportes", "Otros"});
        setSpinner(departmentSpinner, new String[]{"Todos los departamentos", "Ahuachapán", "Cabañas", "Chalatenango", "Cuscatlán", "La Libertad", "La Paz", "La Unión", "Morazán", "San Miguel", "San Salvador", "San Vicente", "Santa Ana", "Sonsonate", "Usulután"});
        root.findViewById(R.id.exploreApply).setOnClickListener(v -> fetch());
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { filterLocal(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        loadCatalogs();
        fetch();
        return root;
    }

    private void setSpinner(Spinner spinner, String[] values) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_item, values);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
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
                if (!isAdded() || !response.isSuccessful() || response.body() == null) return;
                Spinner target = categories ? categorySpinner : departmentSpinner;
                String previouslySelected = target.getSelectedItemPosition() > 0
                        ? String.valueOf(target.getSelectedItem()) : "";
                List<String> options = new ArrayList<>();
                options.add(categories ? "Todas las categorías" : "Todos los departamentos");
                for (JsonElement item : response.body()) {
                    if (item.isJsonPrimitive()) options.add(item.getAsString());
                }
                if (options.size() > 1) {
                    setSpinner(target, options.toArray(new String[0]));
                    for (int i = 1; i < options.size(); i++) {
                        if (options.get(i).equalsIgnoreCase(previouslySelected)) {
                            target.setSelection(i);
                            break;
                        }
                    }
                }
            }
            @Override public void onFailure(@NonNull Call<JsonArray> call, @NonNull Throwable e) {}
        });
    }

    private void fetch() {
        if (query != null) query.cancel();
        String category = categorySpinner.getSelectedItemPosition() == 0 ? null
                : String.valueOf(categorySpinner.getSelectedItem());
        String department = departmentSpinner.getSelectedItemPosition() == 0 ? null
                : String.valueOf(departmentSpinner.getSelectedItem());
        status.setText("Buscando publicaciones...");
        query = MarketplaceClient.api(requireContext()).explore(category, department, 500);
        query.enqueue(new Callback<JsonArray>() {
            @Override
            public void onResponse(@NonNull Call<JsonArray> call, @NonNull Response<JsonArray> response) {
                if (!isAdded() || call.isCanceled()) return;
                if (!response.isSuccessful() || response.body() == null) {
                    status.setText(
                            FriendlyError.fromResponse(response)
                    );
                    return;
                }
                results.clear();
                for (JsonElement element : response.body()) {
                    if (element.isJsonObject()) results.add(new PostItem(element.getAsJsonObject()));
                }
                filterLocal();
            }
            @Override
            public void onFailure(@NonNull Call<JsonArray> call, @NonNull Throwable e) {
                if (isAdded() && !call.isCanceled()) status.setText(
                        FriendlyError.fromThrowable(e)
                );
            }
        });
    }

    private void filterLocal() {
        if (adapter == null || search == null) return;
        String needle = search.getText().toString().trim().toLowerCase(Locale.ROOT);
        List<PostItem> filtered = new ArrayList<>();
        for (PostItem post : results) {
            String haystack = (post.title + " " + post.description + " "
                    + post.category + " " + post.department).toLowerCase(Locale.ROOT);
            if (needle.isEmpty() || haystack.contains(needle)) filtered.add(post);
        }
        adapter.replace(filtered);
        if (status != null) status.setText(filtered.isEmpty() ? "Sin resultados" : "");
    }

    @Override
    public void onResume() {
        super.onResume();
        offlineRefresh.start();
    }

    @Override
    public void onPause() {
        offlineRefresh.stop();
        super.onPause();
    }

    @Override
    public void onDestroyView() {
        if (query != null) query.cancel();
        super.onDestroyView();
    }
}
