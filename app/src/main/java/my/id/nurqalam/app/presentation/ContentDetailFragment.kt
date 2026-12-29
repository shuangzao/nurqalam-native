package my.id.nurqalam.app.presentation

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import my.id.nurqalam.app.databinding.ContentDetailFragmentBinding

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
        val binding = ContentDetailFragmentBinding.inflate(inflater, container, false)
        val ctx = requireContext()
        val judul = arguments?.getString("judul").orEmpty()
        val arab = arguments?.getString("arab").orEmpty()
        val isi = arguments?.getString("isi").orEmpty()
        val meta = arguments?.getString("meta").orEmpty()

        binding.backBar.backLabel.text = "KEMBALI"
        binding.backBar.backButton.pressScale()
        binding.backBar.backButton.setOnClickListener {
            parentFragmentManager.popBackStack()
        }
        binding.backBar.aaButton.visibility = View.VISIBLE
        binding.backBar.aaButton.pressScale()
        binding.backBar.aaButton.setOnClickListener {
            ReadingSettings.showSheet(ctx, "detail") { }
        }

        if (meta.isNotBlank()) binding.detailMeta.root.text = meta
        else binding.detailMeta.root.visibility = View.GONE
        binding.detailTitle.root.text = judul
        binding.detailTitle.root.textSize = 22f
        if (arab.isNotBlank()) {
            binding.detailArab.apply {
                visibility = View.VISIBLE
                text = if (ReadingSettings.tajwid(ctx))
                    ReadingSettings.tajwidColorize(ctx, arab) else arab
                textSize = ReadingSettings.scaledArab(ctx, 30f)
                typeface = ReadingSettings.typeface(ctx)
                setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
            }
            binding.detailOrnament.root.visibility = View.VISIBLE
        } else {
            binding.detailArab.visibility = View.GONE
            binding.detailOrnament.root.visibility = View.GONE
        }
        if (isi.isNotBlank()) binding.detailIsi.apply {
            visibility = View.VISIBLE
            text = isi
            textSize = ReadingSettings.scaledArti(ctx, 16f)
            setLineSpacing(0f, ReadingSettings.lineHeight(ctx))
        }
        binding.detailCard.riseIn()
        return binding.root
    }
}
