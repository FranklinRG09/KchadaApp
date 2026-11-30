
package com.proy.kchada.activities;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;

import com.google.android.material.navigation.NavigationView;
import com.proy.kchada.R;
import com.proy.kchada.fragments.HomeFragment;
import com.proy.kchada.fragments.ExploreFragment;
import com.proy.kchada.fragments.MessagesFragment;
import com.proy.kchada.fragments.NewPostFragment;
import com.proy.kchada.fragments.NotificationsFragment;
import com.proy.kchada.fragments.ProfileFragment;
import com.proy.kchada.network.RetrofitClient;
import com.proy.kchada.security.SessionManager;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MainActivity extends AppCompatActivity {

    private static final int HOME = 0;
    private static final int MESSAGES = 1;
    private static final int CREATE = 2;
    private static final int NOTIFICATIONS = 3;
    private static final int PROFILE = 4;
    private static final int EXPLORE = 5;

    private DrawerLayout drawerLayout;
    private NavigationView navigationDrawer;

    private TextView tvToolbarTitle;

    private View btnMenu;
    private View btnSearch;

    private View navHome;
    private View navMessages;
    private View navCreate;
    private View navNotifications;
    private View navProfile;

    private SessionManager sessionManager;

    private int currentSection = HOME;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        sessionManager = new SessionManager(this);

        initializeViews();
        configureToolbar();
        configureBottomNavigation();
        configureDrawer();
        configureBackNavigation();

        if (savedInstanceState == null) {
            showSection(HOME);
        } else {
            currentSection = savedInstanceState.getInt(
                    "currentSection",
                    HOME
            );

            updateNavigation();
        }
    }

    private void initializeViews() {

        drawerLayout = findViewById(R.id.drawerLayout);
        navigationDrawer = findViewById(R.id.navigationDrawer);

        tvToolbarTitle = findViewById(R.id.tvToolbarTitle);

        btnMenu = findViewById(R.id.btnMenu);
        btnSearch = findViewById(R.id.btnSearch);

        navHome = findViewById(R.id.navHome);
        navMessages = findViewById(R.id.navMessages);
        navCreate = findViewById(R.id.navCreate);
        navNotifications = findViewById(R.id.navNotifications);
        navProfile = findViewById(R.id.navProfile);
    }

    private void configureToolbar() {

        btnMenu.setOnClickListener(v ->
                drawerLayout.openDrawer(GravityCompat.START)
        );

        btnSearch.setOnClickListener(v ->
                showSection(EXPLORE)
        );
    }

    private void configureBottomNavigation() {

        navHome.setOnClickListener(v ->
                showSection(HOME)
        );

        navMessages.setOnClickListener(v ->
                showSection(MESSAGES)
        );

        navCreate.setOnClickListener(v ->
                showSection(CREATE)
        );

        navNotifications.setOnClickListener(v ->
                showSection(NOTIFICATIONS)
        );

        navProfile.setOnClickListener(v ->
                showSection(PROFILE)
        );
    }

    private void configureDrawer() {

        navigationDrawer.setNavigationItemSelectedListener(item -> {

            int id = item.getItemId();

            drawerLayout.closeDrawer(GravityCompat.START);

            if (id == R.id.drawerHome) {

                showSection(HOME);

            } else if (id == R.id.drawerExplore) {

                showSection(EXPLORE);

            } else if (id == R.id.drawerMessages) {

                showSection(MESSAGES);

            } else if (id == R.id.drawerCreate) {

                showSection(CREATE);

            } else if (id == R.id.drawerNotifications) {

                showSection(NOTIFICATIONS);

            } else if (id == R.id.drawerProfile) {

                showSection(PROFILE);

            } else if (id == R.id.drawerTheme) {

                toggleTheme();

            } else if (id == R.id.drawerLogout) {

                confirmLogout();
            }

            return true;
        });
    }

    public void openHome() {
        showSection(HOME);
    }

    private void showSection(int section) {

        if (isFinishing() || isDestroyed()) {
            return;
        }

        Fragment fragment;

        switch (section) {

            case MESSAGES:
                fragment = new MessagesFragment();
                break;

            case CREATE:
                fragment = new NewPostFragment();
                break;

            case NOTIFICATIONS:
                fragment = new NotificationsFragment();
                break;

            case PROFILE:
                fragment = new ProfileFragment();
                break;

            case EXPLORE:
                fragment = new ExploreFragment();
                break;

            case HOME:
            default:
                fragment = new HomeFragment();
                section = HOME;
                break;
        }

        currentSection = section;

        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer, fragment)
                .commit();

        updateNavigation();
    }

    private void updateNavigation() {

        String title;

        switch (currentSection) {

            case MESSAGES:
                title = "Mensajes";
                break;

            case CREATE:
                title = "Nueva publicación";
                break;

            case NOTIFICATIONS:
                title = "Notificaciones";
                break;

            case PROFILE:
                title = "Perfil";
                break;

            case EXPLORE:
                title = "Explorar";
                break;

            case HOME:
            default:
                title = "KCHADA";
                break;
        }

        tvToolbarTitle.setText(title);

        navHome.setAlpha(0.6f);
        navMessages.setAlpha(0.6f);
        navCreate.setAlpha(0.6f);
        navNotifications.setAlpha(0.6f);
        navProfile.setAlpha(0.6f);

        switch (currentSection) {

            case HOME:
                navHome.setAlpha(1f);
                break;

            case MESSAGES:
                navMessages.setAlpha(1f);
                break;

            case CREATE:
                navCreate.setAlpha(1f);
                break;

            case NOTIFICATIONS:
                navNotifications.setAlpha(1f);
                break;

            case PROFILE:
                navProfile.setAlpha(1f);
                break;

            default:
                break;
        }
    }

    private void configureBackNavigation() {

        getOnBackPressedDispatcher().addCallback(
                this,
                new OnBackPressedCallback(true) {

                    @Override
                    public void handleOnBackPressed() {

                        if (drawerLayout.isDrawerOpen(
                                GravityCompat.START
                        )) {

                            drawerLayout.closeDrawer(
                                    GravityCompat.START
                            );

                            return;
                        }

                        if (currentSection != HOME) {

                            showSection(HOME);
                            return;
                        }

                        setEnabled(false);

                        getOnBackPressedDispatcher()
                                .onBackPressed();
                    }
                }
        );
    }

    private void toggleTheme() {

        SharedPreferences preferences =
                getSharedPreferences(
                        "kchada_settings",
                        MODE_PRIVATE
                );

        int currentMode =
                AppCompatDelegate.getDefaultNightMode();

        int newMode;

        if (currentMode ==
                AppCompatDelegate.MODE_NIGHT_YES) {

            newMode = AppCompatDelegate.MODE_NIGHT_NO;

        } else {

            newMode = AppCompatDelegate.MODE_NIGHT_YES;
        }

        preferences.edit()
                .putInt("theme_mode", newMode)
                .apply();

        AppCompatDelegate.setDefaultNightMode(newMode);
    }

    private void confirmLogout() {

        new AlertDialog.Builder(this)
                .setTitle("Cerrar sesión")
                .setMessage(
                        "¿Deseas cerrar tu sesión?"
                )
                .setNegativeButton(
                        "Cancelar",
                        (dialog, which) -> dialog.dismiss()
                )
                .setPositiveButton(
                        "Cerrar sesión",
                        (dialog, which) -> logout()
                )
                .show();
    }

    private void logout() {

        RetrofitClient.api(this)
                .logout()
                .enqueue(new Callback<Void>() {

                    @Override
                    public void onResponse(
                            Call<Void> call,
                            Response<Void> response
                    ) {

                        if (response.isSuccessful()) {

                            clearSessionAndExit();

                        } else {

                            showLogoutError();
                        }
                    }

                    @Override
                    public void onFailure(
                            Call<Void> call,
                            Throwable throwable
                    ) {

                        showLogoutError();
                    }
                });
    }

    private void showLogoutError() {

        if (isFinishing() || isDestroyed()) {
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Error de conexión")
                .setMessage(
                        "No se pudo confirmar el cierre de sesión. ¿Deseas reintentar o salir del dispositivo?"
                )
                .setPositiveButton(
                        "Reintentar",
                        (dialog, which) -> logout()
                )
                .setNegativeButton(
                        "Cancelar",
                        (dialog, which) -> dialog.dismiss()
                )
                .setNeutralButton(
                        "Salir del dispositivo",
                        (dialog, which) -> clearSessionAndExit()
                )
                .show();
    }

    private void clearSessionAndExit() {

        sessionManager.clear();

        Intent intent = new Intent(
                MainActivity.this,
                AuthActivity.class
        );

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK |
                        Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {

        outState.putInt(
                "currentSection",
                currentSection
        );

        super.onSaveInstanceState(outState);
    }
}
