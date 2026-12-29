package my.id.nurqalam.app.presentation

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import my.id.nurqalam.app.R

/** Detail generik konten panjang (doa/hadits/nama/asma/bookmark). */
class ContentDetailFragment : Fragment() {
    companion object {
        fun newInstance(judul: String, arab: String, isi: String, meta: String = "") =
            ContentDetailFragment().apply {
                arguments = Bundle().apply {
                    putString("judul", judul); putString("arab", arab)
                    putString("isi", isi); putString("meta", meta)
                }
            }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val (view, root) = scrollRoot(inflater, container)
        val ctx = requireContext()
        val judul = arguments?.getString("judul").orEmpty()
        val arab = arguments?.getString("arab").orEmpty()
        val isi = arguments?.getString("isi").orEmpty()
        val meta = arguments?.getString("meta").orEmpty()
        root.addView(ctx.backBar("KEMBALI",
            { parentFragmentManager.popBackStack() }) {
            ReadingSettings.showSheet(ctx, "detail") { }
        })
        val card = ctx.card().apply { transitionName = "content_detail" }
        if (meta.isNotBlank()) card.addView(ctx.sub(meta))
        card.addView(ctx.title(judul, 22f))
        if (arab.isNotBlank()) {
            card.addView(ctx.arabText(arab, 30f))
            card.addView(ctx.ornament())
        }
        if (isi.isNotBlank()) card.addView(TextView(ctx).apply {
            text = isi
            textSize = ReadingSettings.scaledArti(ctx, 16f)
            setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
            setTextColor(ctx.color(R.color.text))
            layoutParams = LinearLayout.LayoutParams(-1, -2)
                .apply { topMargin = ctx.dp(6) }
        })
        card.riseIn()
        root.addView(card)
        root.addView(View(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(110))
        })
        return view
    }
}
