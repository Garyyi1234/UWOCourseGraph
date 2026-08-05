import java.io.BufferedReader;
import java.util.*;
import java.io.FileReader;
import java.io.IOException;

/* SAMPLE COURSE FORMAT - INCLUDES NEWLINE AT BOTTOM ---------------------------------------
<h4>COMPSCI 1020A - FOUNDATIONS OF COMPUTER SCI</h4>
<p class="font-md"><b>Course Description:</b> This introductory computer science course covers core concepts such as logic, proofs, number systems, and probability theory, linking theory to practical applications. It highlights various Computer Science streams and their real-world uses, preparing students for second-year courses and guiding their future academic and career paths.
Antirequisite(s): None
Extra Information: 3 lecture hours.</p>
<b>REQUISITES:</b> Prerequisite(s): (Ontario Secondary School MHF4U and Ontario Secondary School MCV4U) or Mathematics 0110A/B; and registration in the Computer Science Program or completion of first-year requirements.

*/

public class BuildCourses
{
    public static void main(String[] args) throws IOException
    {
        String fileName = "BiochemCourses_List.txt";
        BufferedReader f = new BufferedReader(new FileReader(fileName));
        
        
        ArrayList<Course> courseList = new ArrayList<>();


        loadCourses(courseList, f);

        f.close();

        for(Course course: courseList)
        {
            System.out.println(course.getSubject()[0]);
        }
    }

    public static void loadCourses(ArrayList<Course> courseList, BufferedReader f) throws IOException
    {
        String courseTempString = f.readLine(); //title line
        try
        {
            while(true)
            {
                System.out.println(courseTempString);
                String title = courseTempString.substring(courseTempString.indexOf(" - "), courseTempString.length()-5); //substring from first " - " to 5 chars before end (cuts </h4> closing tag)
                String[] subject = {courseTempString.substring(4,courseTempString.indexOf(' '))};   //this will always work because the subject is always one string (i.e. COMPSCI, BIOCHEM, ADS (analytics and decision science), etc)
                int code = Integer.parseInt(courseTempString.substring(courseTempString.indexOf(' ')+1, courseTempString.indexOf(' ')+5));  //substring from index of first space +1 to first space +5, parsed to int
                
                courseTempString = f.readLine();    //description line
                String description = courseTempString.substring(courseTempString.indexOf("</b> "));
                
                f.readLine();   //consumes antireqs line. We'll return to this later
                
                String extraInfo = f.readLine();    //Extra Info line
                
                
                
                f.readLine();   //consumes prereqs line. We'll return to this later
                
                f.readLine(); //consumes empty spacing line
                courseList.add(new Course(code, subject, title, description, extraInfo, null, null));
                //prereqs and antireqs are added later
                
                courseTempString = f.readLine(); //title line
            }
        }
        catch(NullPointerException e)
        {
            System.out.println(e);
        }
    }
    
    public static void findCourse(String subject, int code)
    {

    }
}