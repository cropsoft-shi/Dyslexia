package ee.example.a

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.google.android.material.bottomnavigation.BottomNavigationView
import ee.example.a.fragment.FragmentA
import ee.example.a.fragment.FragmentB
import ee.example.a.fragment.FragmentC

class MainActivity : AppCompatActivity() {

    private lateinit var currentFragment: Fragment

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 设置 Activity 的布局文件
        setContentView(R.layout.activity_main)

        // 设置默认显示的 Fragment
        currentFragment = FragmentA()
        supportFragmentManager.beginTransaction().replace(R.id.content, currentFragment).commit()

        // 确保这里找到的 BottomNavigationView 不为 null
        val bottomNavigationView = findViewById<BottomNavigationView>(R.id.bottomNavigationView) ?: throw IllegalStateException("BottomNavigationView is null, check the layout file.")

        // 设置 OnItemSelectedListener
        bottomNavigationView.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.AAA -> {
                    currentFragment = FragmentA()
                    true
                }
                R.id.BBB -> {
                    currentFragment = FragmentB()
                    true
                }
                R.id.CCC -> {
                    currentFragment = FragmentC()
                    true
                }
                else -> false
            }.also {
                if (it) {
                    supportFragmentManager.beginTransaction().replace(R.id.content, currentFragment).commit()
                }
            }
        }
    }
}