package com.proy.kchada.marketplace;

import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;

import java.util.ArrayList;
import java.util.List;

public final class PostPhotoCarousel {

    private PostPhotoCarousel() {
    }

    public static List<String> urls(
            List<String> list,
            String fallback
    ) {
        List<String> clean = new ArrayList<>();

        if (list != null) {
            for (String url : list) {
                if (url != null
                        && url.startsWith("https://")
                        && !clean.contains(url)) {

                    clean.add(url);

                    if (clean.size() == 3) {
                        break;
                    }
                }
            }
        }

        if (clean.isEmpty()
                && fallback != null
                && fallback.startsWith("https://")) {
            clean.add(fallback);
        }

        return clean;
    }

    public static void bind(
            ImageView image,
            TextView counter,
            TextView dots,
            List<String> sources,
            Runnable onTap
    ) {

        List<String> photos = sources == null
                ? new ArrayList<>()
                : new ArrayList<>(sources);

        final int[] index = {0};

        render(image, counter, dots, photos, 0);

        image.setClickable(true);

        image.setOnClickListener(v -> {
            if (onTap != null) {
                onTap.run();
            }
        });

        image.setOnTouchListener(new View.OnTouchListener() {

            float downX;
            float downY;

            @Override
            public boolean onTouch(
                    View view,
                    MotionEvent event
            ) {

                switch (event.getActionMasked()) {

                    case MotionEvent.ACTION_DOWN:
                        downX = event.getX();
                        downY = event.getY();
                        return true;

                    case MotionEvent.ACTION_MOVE:
                        if (Math.abs(
                                event.getX() - downX
                        ) > 18) {
                            view.getParent()
                                    .requestDisallowInterceptTouchEvent(true);
                        }
                        return true;

                    case MotionEvent.ACTION_UP:

                        float dx = event.getX() - downX;
                        float dy = event.getY() - downY;

                        if (Math.abs(dx) > 55
                                && Math.abs(dx) > Math.abs(dy)
                                && photos.size() > 1) {

                            index[0] = Math.max(
                                    0,
                                    Math.min(
                                            photos.size() - 1,
                                            index[0]
                                                    + (dx < 0 ? 1 : -1)
                                    )
                            );

                            render(
                                    image,
                                    counter,
                                    dots,
                                    photos,
                                    index[0]
                            );

                        } else if (Math.abs(dx) < 18
                                && Math.abs(dy) < 18) {

                            view.performClick();
                        }
                        return true;

                    case MotionEvent.ACTION_CANCEL:
                        return true;

                    default:
                        return false;
                }
            }
        });
    }

    private static void render(
            ImageView image,
            TextView counter,
            TextView dots,
            List<String> photos,
            int index
    ) {

        String uri = photos.isEmpty()
                ? null
                : photos.get(index);

        Glide.with(image)
                .load(uri)
                .diskCacheStrategy(DiskCacheStrategy.ALL)
                .placeholder(
                        android.R.drawable.ic_menu_gallery
                )
                .error(
                        android.R.drawable.ic_menu_gallery
                )
                .centerCrop()
                .into(image);

        if (counter != null) {

            counter.setVisibility(
                    photos.size() > 1
                            ? View.VISIBLE
                            : View.GONE
            );

            counter.setText(
                    (index + 1) + "/" + photos.size()
            );
        }

        if (dots != null) {

            dots.setVisibility(
                    photos.size() > 1
                            ? View.VISIBLE
                            : View.GONE
            );

            StringBuilder text = new StringBuilder();

            for (int i = 0; i < photos.size(); i++) {
                if (i > 0) {
                    text.append("  ");
                }

                text.append(
                        i == index ? "●" : "○"
                );
            }

            dots.setText(text.toString());
        }
    }
}
