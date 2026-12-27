import unittest
from PIL import Image
import play


class Checks(unittest.TestCase):
    def test_scene(self):
        image=Image.new('L',(320,180))
        image.putdata([255*((i%320//10)%2) for i in range(320*180)])
        step={'reference':play.signature(image),'points':[[.3,.4],[.3,.4]],'ms':80,'t':0}
        self.assertTrue(play.matches(image,step,16/9))
        self.assertFalse(play.matches(image,step,4/3))
        self.assertFalse(play.matches(Image.new('L',image.size),step,16/9))
        play.actions({'steps':[step]})
        with self.assertRaises(ValueError):
            play.actions({'steps':[step,step]})
        with self.assertRaises(ValueError):
            play.actions({'steps':[dict(step,result=step['reference'],resultTime=1)]})


if __name__=='__main__':
    unittest.main()
