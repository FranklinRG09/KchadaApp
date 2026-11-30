package com.proy.kchada.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.proy.kchada.R;

public abstract class PlaceholderFragment extends Fragment {

    protected abstract String screenTitle();

    protected abstract String screenDescription();

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {

        View view = inflater.inflate(
                R.layout.fragment_placeholder,
                container,
                false
        );

        TextView title =
                view.findViewById(R.id.tvPlaceholderTitle);

        TextView description =
                view.findViewById(R.id.tvPlaceholderDescription);

        title.setText(screenTitle());
        description.setText(screenDescription());

        return view;
    }
}